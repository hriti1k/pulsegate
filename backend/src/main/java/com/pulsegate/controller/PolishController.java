package com.pulsegate.controller;

import com.pulsegate.model.Project;
import com.pulsegate.model.UiAuditReport;
import com.pulsegate.repository.ProjectRepository;
import com.pulsegate.repository.UiAuditReportRepository;
import com.pulsegate.service.PolishAuditorService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/polish")
@RequiredArgsConstructor
public class PolishController {

    private final ProjectRepository projectRepo;
    private final com.pulsegate.security.ProjectAccess access;
    private final UiAuditReportRepository auditRepo;
    private final PolishAuditorService polishService;

    @GetMapping("/{projectId}/overview")
    public Map<String, Object> getPolishOverview(@PathVariable UUID projectId) {
        access.require(projectId);
        List<UiAuditReport> reports = auditRepo.findTop10ByProjectIdOrderByCreatedAtDesc(projectId);
        double avgCraft = reports.stream().mapToInt(UiAuditReport::getCraftScore).average().orElse(100.0);

        Map<String, Object> res = new HashMap<>();
        res.put("reports", reports);
        res.put("avgCraftScore", Math.round(avgCraft));
        return res;
    }

    @PostMapping("/{projectId}/audit")
    public UiAuditReport runUiAudit(@PathVariable UUID projectId, @RequestBody Map<String, String> req) {
        access.require(projectId);
        Project project = projectRepo.findById(projectId).orElseThrow();
        String screenName = req.getOrDefault("screenName", "Dashboard Screen");
        String sourceType = req.getOrDefault("sourceType", "CODE");
        String codeOrUrl = req.getOrDefault("codeOrUrl", "");
        return polishService.auditAndPolish(project, screenName, sourceType, codeOrUrl);
    }
}
