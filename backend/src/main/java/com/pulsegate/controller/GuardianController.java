package com.pulsegate.controller;

import com.pulsegate.model.*;
import com.pulsegate.repository.*;
import com.pulsegate.service.GuardianPolicyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/guardian")
@RequiredArgsConstructor
public class GuardianController {

    private final ProjectRepository projectRepo;
    private final com.pulsegate.security.ProjectAccess access;
    private final ShieldRuleRepository ruleRepo;
    private final DoctorAlertRepository alertRepo;
    private final AiDiagnosisRepository diagnosisRepo;
    private final GuardianActionRepository actionRepo;
    private final IncidentMemoryRepository memoryRepo;
    private final UiAuditReportRepository polishRepo;
    private final GuardianPolicyService policyService;

    @GetMapping("/{projectId}/overview")
    public Map<String, Object> getGuardianOverview(@PathVariable UUID projectId) {
        access.require(projectId);
        List<GuardianAction> actions = actionRepo.findByProjectIdOrderByCreatedAtDesc(projectId);

        List<IncidentMemory> allMemories = memoryRepo.findByProjectIdOrderByCreatedAtDesc(projectId);
        List<IncidentMemory> activeMemories = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (IncidentMemory m : allMemories) {
            if (m.getExpiresAt() != null && m.getExpiresAt().isBefore(now)) {
                memoryRepo.delete(m);
            } else {
                activeMemories.add(m);
            }
        }

        long pendingCount = actions.stream().filter(a -> "PENDING".equals(a.getStatus())).count();
        long secretAlerts = actions.stream().filter(a -> a.getSecretWarning() != null).count()
                + activeMemories.stream().filter(m -> Boolean.TRUE.equals(m.getSecretDetected())).count();

        Map<String, Object> res = new HashMap<>();
        res.put("actions", actions);
        res.put("memories", activeMemories);
        res.put("pendingCount", pendingCount);
        res.put("secretAlerts", secretAlerts);
        return res;
    }

    @PostMapping("/{projectId}/actions")
    public ResponseEntity<?> submitProposedAction(@PathVariable UUID projectId, @RequestBody Map<String, String> req) {
        access.require(projectId);
        Project project = projectRepo.findById(projectId).orElseThrow();
        String filePath = req.getOrDefault("filePath", "");
        String afterContent = req.getOrDefault("afterContent", "");

        try {
            policyService.validateSafeWorkspacePath(filePath);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }

        String secretWarning = policyService.detectSecrets(afterContent);

        GuardianAction action = GuardianAction.builder()
                .project(project)
                .title(req.getOrDefault("title", "Proposed Code Change"))
                .filePath(filePath.trim())
                .sourceModule(req.getOrDefault("sourceModule", "AI_AGENT"))
                .beforeContent(req.getOrDefault("beforeContent", "// Original file content"))
                .afterContent(afterContent)
                .secretWarning(secretWarning)
                .status("PENDING")
                .build();

        return ResponseEntity.ok(actionRepo.save(action));
    }

    @PostMapping("/actions/{actionId}/approve")
    public ResponseEntity<?> approveAction(@PathVariable Long actionId) {
        GuardianAction action = actionRepo.findById(actionId).orElseThrow();
        access.require(action.getProject().getId());
        if (!"PENDING".equals(action.getStatus())) return ResponseEntity.status(409).body(Map.of("error", "Invalid action state"));
        if (action.getSecretWarning() != null || policyService.detectSecrets(action.getAfterContent()) != null) return ResponseEntity.badRequest().body(Map.of("error", "Approval blocked: remove detected secrets first"));
        action.setStatus("APPROVED");
        action.setReviewedAt(LocalDateTime.now());
        return ResponseEntity.ok(actionRepo.save(action));
    }

    @PostMapping("/actions/{actionId}/reject")
    public ResponseEntity<?> rejectAction(@PathVariable Long actionId) {
        GuardianAction action = actionRepo.findById(actionId).orElseThrow();
        access.require(action.getProject().getId());
        if (!"PENDING".equals(action.getStatus())) return ResponseEntity.status(409).body(Map.of("error", "Invalid action state"));
        action.setStatus("REJECTED");
        action.setReviewedAt(LocalDateTime.now());
        return ResponseEntity.ok(actionRepo.save(action));
    }

    @PostMapping("/actions/{actionId}/rollback")
    public ResponseEntity<?> rollbackAction(@PathVariable Long actionId) {
        GuardianAction action = actionRepo.findById(actionId).orElseThrow();
        access.require(action.getProject().getId());
        if (!"APPROVED".equals(action.getStatus())) return ResponseEntity.status(409).body(Map.of("error", "Invalid action state"));
        action.setStatus("ROLLED_BACK");
        action.setReviewedAt(LocalDateTime.now());
        return ResponseEntity.ok(actionRepo.save(action));
    }

    @PostMapping("/{projectId}/memories")
    public IncidentMemory createMemory(@PathVariable UUID projectId, @RequestBody Map<String, Object> req) {
        access.require(projectId);
        Project project = projectRepo.findById(projectId).orElseThrow();
        String content = String.valueOf(req.getOrDefault("content", ""));
        String secretWarning = policyService.detectSecrets(content);

        LocalDateTime expiresAt = null;
        Object expiryMinsObj = req.get("expiryMinutes");
        if (expiryMinsObj != null && !expiryMinsObj.toString().isBlank()) {
            long mins = Long.parseLong(expiryMinsObj.toString());
            if (mins > 0) expiresAt = LocalDateTime.now().plusMinutes(mins);
        }

        IncidentMemory memory = IncidentMemory.builder()
                .project(project)
                .title(String.valueOf(req.getOrDefault("title", "Incident Note")))
                .category(String.valueOf(req.getOrDefault("category", "INCIDENT_POSTMORTEM")))
                .content(content)
                .tags(String.valueOf(req.getOrDefault("tags", "")))
                .secretDetected(secretWarning != null)
                .expiresAt(expiresAt)
                .build();

        return memoryRepo.save(memory);
    }

    @DeleteMapping("/memories/{memoryId}")
    public ResponseEntity<?> deleteMemory(@PathVariable Long memoryId) {
        IncidentMemory memory = memoryRepo.findById(memoryId).orElseThrow();
        access.require(memory.getProject().getId());
        memoryRepo.delete(memory);
        return ResponseEntity.ok(Map.of("message", "Memory deleted"));
    }

    @GetMapping("/{projectId}/handover")
    public Map<String, Object> exportProjectHandover(@PathVariable UUID projectId) {
        access.require(projectId);
        Project project = projectRepo.findById(projectId).orElseThrow();
        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("exportedAt", LocalDateTime.now().toString());
        bundle.put("platform", "PulseGate v3.0 (Shield + Doctor + Guardian + Polish)");
        bundle.put("project", project);
        bundle.put("shieldRules", ruleRepo.findByProjectId(projectId).orElse(null));
        bundle.put("doctorAlerts", alertRepo.findByProjectIdOrderByCreatedAtDesc(projectId));
        bundle.put("aiDiagnoses", diagnosisRepo.findTop10ByProjectIdOrderByCreatedAtDesc(projectId));
        bundle.put("guardianActions", actionRepo.findByProjectIdOrderByCreatedAtDesc(projectId));
        bundle.put("incidentMemories", memoryRepo.findByProjectIdOrderByCreatedAtDesc(projectId));
        bundle.put("uiAuditReports", polishRepo.findTop10ByProjectIdOrderByCreatedAtDesc(projectId));
        return bundle;
    }
}
