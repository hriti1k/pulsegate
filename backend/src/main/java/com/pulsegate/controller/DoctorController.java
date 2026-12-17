package com.pulsegate.controller;

import com.pulsegate.model.*;
import com.pulsegate.repository.*;
import com.pulsegate.service.AnomalyDetectionService;
import com.pulsegate.service.GeminiDoctorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/doctor")
@RequiredArgsConstructor
public class DoctorController {

    private final ProjectRepository projectRepo;
    private final com.pulsegate.security.ProjectAccess access;
    private final RequestLogRepository logRepo;
    private final DoctorAlertRepository alertRepo;
    private final AiDiagnosisRepository diagnosisRepo;
    private final AnomalyDetectionService anomalyService;
    private final GeminiDoctorService geminiService;

    @GetMapping("/{projectId}/overview")
    public Map<String, Object> getDoctorOverview(@PathVariable UUID projectId) {
        access.require(projectId);
        List<DoctorAlert> alerts = alertRepo.findByProjectIdOrderByCreatedAtDesc(projectId);
        List<AiDiagnosis> diagnoses = diagnosisRepo.findTop10ByProjectIdOrderByCreatedAtDesc(projectId);
        List<RequestLog> recentLogs = logRepo.findTop40ByProjectIdOrderByCreatedAtDesc(projectId);

        long activeAlerts = alerts.stream().filter(a -> "ACTIVE".equals(a.getStatus())).count();
        long errorLogs = recentLogs.stream().filter(l -> l.getStatusCode() >= 500).count();
        int healthScore = Math.max(15, (int) (100 - (activeAlerts * 15) - (errorLogs * 4)));

        Map<String, Object> result = new HashMap<>();
        result.put("healthScore", healthScore);
        result.put("alerts", alerts);
        result.put("diagnoses", diagnoses);
        return result;
    }

    @PostMapping("/{projectId}/scan-now")
    public ResponseEntity<?> triggerAnomalyScan(@PathVariable UUID projectId) {
        access.require(projectId);
        Project project = projectRepo.findById(projectId).orElseThrow();
        anomalyService.analyzeProjectLogs(project);
        return ResponseEntity.ok(Map.of("message", "Anomaly scan completed"));
    }

    @PostMapping("/{projectId}/diagnose-alert/{alertId}")
    public AiDiagnosis diagnoseAlert(@PathVariable UUID projectId, @PathVariable Long alertId) {
        access.require(projectId);
        Project project = projectRepo.findById(projectId).orElseThrow();
        DoctorAlert alert = alertRepo.findById(alertId).orElseThrow();
        access.require(alert.getProject().getId());

        if (!alert.getProject().getId().equals(projectId)) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        String context = String.format(
                "Alert Type: %s | Severity: %s | Endpoint: %s | Title: %s | Details: %s",
                alert.getAlertType(), alert.getSeverity(), alert.getEndpoint(), alert.getTitle(), alert.getDescription()
        );
        return geminiService.diagnoseIssue(project, alertId, context);
    }

    @PostMapping("/{projectId}/quick-diagnose")
    public AiDiagnosis quickDiagnose(@PathVariable UUID projectId, @RequestBody Map<String, String> req) {
        access.require(projectId);
        Project project = projectRepo.findById(projectId).orElseThrow();
        String rawInput = req.getOrDefault("errorContext", "");
        return geminiService.diagnoseIssue(project, null, rawInput);
    }

    @PutMapping("/alerts/{alertId}/resolve")
    public ResponseEntity<?> resolveAlert(@PathVariable Long alertId) {
        DoctorAlert alert = alertRepo.findById(alertId).orElseThrow();
        access.require(alert.getProject().getId());
        alert.setStatus("RESOLVED");
        alertRepo.save(alert);
        return ResponseEntity.ok(Map.of("message", "Alert marked as resolved"));
    }
}
