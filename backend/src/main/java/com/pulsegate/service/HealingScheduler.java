package com.pulsegate.service;
import com.pulsegate.model.*;
import com.pulsegate.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
@Service @RequiredArgsConstructor
public class HealingScheduler {
 private final ProjectRepository projects;
 private final DoctorAlertRepository alerts;
 private final AiDiagnosisRepository diagnoses;
 private final HealingJobRepository jobs;
 private final GeminiDoctorService doctor;
 @Scheduled(fixedDelay=60000,initialDelay=15000)
 public void scan(){
  for(Project p:projects.findAll()){
   if(Boolean.TRUE.equals(p.getHealingPaused()))continue;
   try {
    var a=alerts.findByProjectIdOrderByCreatedAtDesc(p.getId()).stream().filter(x->"ACTIVE".equals(x.getStatus())).filter(x->!diagnoses.existsByProjectIdAndAlertId(p.getId(),x.getId())||(Boolean.TRUE.equals(x.getRealTraffic())&&java.util.Set.of("APPROVAL","AUTO").contains(java.util.Objects.toString(p.getFixMode(),"SUGGEST"))&&p.getHealingRepository()!=null&&!jobs.existsByProjectIdAndAlertId(p.getId(),x.getId()))).findFirst();
    if(a.isEmpty())continue;
    var alert=a.get();
    // Only send alert category/severity, not arbitrary telemetry, secrets or request payloads.
    if(!diagnoses.existsByProjectIdAndAlertId(p.getId(),alert.getId()))doctor.diagnoseIssue(p,alert.getId(),alert.getAlertType()+" "+alert.getSeverity()+" (automatic monitoring; verify against source)");
    if(Boolean.TRUE.equals(alert.getRealTraffic())&&java.util.Set.of("APPROVAL","AUTO").contains(java.util.Objects.toString(p.getFixMode(),"SUGGEST"))&&p.getHealingRepository()!=null&&!jobs.existsByProjectIdAndAlertId(p.getId(),alert.getId()))jobs.save(HealingJob.builder().projectId(p.getId()).alertId(alert.getId()).alertType(alert.getAlertType()).endpoint(alert.getEndpoint()).context(alert.getTitle()).repository(p.getHealingRepository()).build());
   }catch(Exception e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Healing scan failed for project {}",p.getId());}
  }
 }
}
