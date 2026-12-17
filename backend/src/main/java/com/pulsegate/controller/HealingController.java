package com.pulsegate.controller;
import com.pulsegate.model.*;
import com.pulsegate.repository.*;
import com.pulsegate.service.*;
import com.pulsegate.security.ProjectAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.Instant;
import java.util.*;
@RestController @RequestMapping("/api/healing") @RequiredArgsConstructor
public class HealingController {
 private final ProjectAccess access;
 private final ProjectRepository projects;
 private final HealingJobRepository jobs;
 private final GuardianPolicyService policy;
 private Project project(UUID id){access.require(id);return projects.findById(id).orElseThrow();}
 private void fail(String s){throw new ResponseStatusException(HttpStatus.CONFLICT,s);}
 @GetMapping("/{id}") public Map<String,Object> overview(@PathVariable UUID id){return Map.of("project",project(id),"jobs",jobs.findTop100ByProjectIdOrderByCreatedAtDesc(id));}
 @PutMapping("/{id}/settings") public synchronized Project settings(@PathVariable UUID id,@RequestBody Map<String,String> req){
  Project p=project(id); String mode=HealingSettings.mode(req.getOrDefault("fixMode","SUGGEST"));String repo=HealingSettings.repository(req.get("healingRepository"));
  boolean paused=Boolean.parseBoolean(req.getOrDefault("healingPaused","false"));
  if(!"SUGGEST".equals(mode)&&repo==null)fail("Connect a repository first");
  p.setFixMode(mode);p.setHealingRepository(repo);p.setHealingPaused(paused);return projects.save(p);
 }
 private boolean enabled(Project p, HealingJob j){return !Boolean.TRUE.equals(p.getHealingPaused())&&java.util.Set.of("APPROVAL","AUTO").contains(java.util.Objects.toString(p.getFixMode(),"SUGGEST"))&&Objects.equals(p.getHealingRepository(),j.getRepository());}
 private boolean lowRisk(String path,String before,String after){
  // Only narrow, owner-defined source changes qualify; sensitive code and config always need review.
  String s=path.toLowerCase(Locale.ROOT);String diff=(before+"\n"+after).toLowerCase(Locale.ROOT);
  return s.matches("(src|app)/[a-z0-9_./-]+\\.(java|js|jsx|ts|tsx|py)")&&!s.matches(".*(auth|security|payment|billing|database|migration|credential|token|admin|config|deploy|workflow|secret|password|session).*" )&&!diff.matches("(?s).*(password|secret|credential|authorization|payment|drop table|delete from|processbuilder|child_process|eval\\s*\\().*")&&before.length()<=1000&&after.length()<=1000;
 }
 @PostMapping("/{id}/jobs/{jobId}/{operation}") public synchronized HealingJob change(@PathVariable UUID id,@PathVariable UUID jobId,@PathVariable String operation,@RequestBody(required=false) Map<String,String> input){
  Project p=project(id);HealingJob j=jobs.findById(jobId).filter(x->x.getProjectId().equals(id)).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));Map<String,String> req=input==null?Map.of():input;
  String state=j.getStatus();boolean active=enabled(p,j);
  switch(operation){
   case "prepare" -> {if(!active||!"QUEUED".equals(state))fail("Not available");j.setStatus("PREPARING");}
   case "tested" -> {
    if(!active||!"PREPARING".equals(state))fail("Not available");
    String path=req.getOrDefault("filePath","");policy.validateSafeWorkspacePath(path);
    String before=req.getOrDefault("beforeContent",""),after=req.getOrDefault("afterContent","");String base=req.getOrDefault("baseCommit","");
    if(before.isBlank()||after.isBlank()||before.equals(after)||before.length()>16000||after.length()>16000||!base.matches("[a-f0-9]{40,64}")||policy.detectSecrets(before)!=null||policy.detectSecrets(after)!=null)fail("Unsafe or invalid patch");
    j.setFilePath(path);j.setBeforeContent(before);j.setAfterContent(after);j.setBaseCommit(base);
    j.setStatus("AUTO".equals(p.getFixMode())&&lowRisk(path,before,after)&&"true".equals(req.get("ownerApprovedRule"))?"READY_AUTO":"AWAITING_APPROVAL");j.setDetail("Worker reports tests passed; not deployed");
   }
   case "approve" -> {if(!active||!"AWAITING_APPROVAL".equals(state))fail("Not available");j.setStatus("READY_APPROVED");}
   case "reject" -> {if(!Set.of("QUEUED","PREPARING","AWAITING_APPROVAL","READY_AUTO","READY_APPROVED").contains(state))fail("Not available");j.setStatus("REJECTED");}
   case "publish" -> {if(!active||!("READY_APPROVED".equals(state)||("AUTO".equals(p.getFixMode())&&"READY_AUTO".equals(state))))fail("Not available");j.setStatus("PUBLISHING");}
   case "published" -> {if(!"PUBLISHING".equals(state))fail("Not available");String branch=req.getOrDefault("branch","");if(!branch.equals("pulsegate/fix-"+j.getId()))fail("Unexpected branch");j.setBranch(branch);j.setStatus("BRANCH_PUBLISHED");j.setDetail("Tested branch published; merge and deployment require separate review");}
   case "failed" -> {if(!Set.of("PREPARING","PUBLISHING").contains(state))fail("Not available");j.setStatus("FAILED_DISCARDED");j.setDetail("Worker reported failure; isolated workspace discarded. Check worker logs and remote branch before retrying.");}
   case "retry" -> {if(!active||!Set.of("FAILED_DISCARDED","REJECTED","PREPARING","PUBLISHING","READY_AUTO","READY_APPROVED","AWAITING_APPROVAL").contains(state))fail("Not available");j.setStatus("QUEUED");j.setDetail("Requeued by owner; verify no other worker is active");}
   default -> fail("Unknown operation");
  }
  j.setUpdatedAt(Instant.now());return jobs.save(j);
 }
}
