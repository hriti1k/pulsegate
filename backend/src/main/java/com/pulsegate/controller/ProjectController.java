package com.pulsegate.controller;

import com.pulsegate.model.*;
import com.pulsegate.repository.*;
import com.pulsegate.service.CircuitBreakerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final UserRepository userRepo;
    private final ProjectRepository projectRepo;
    private final com.pulsegate.security.ProjectAccess access;
    private final com.pulsegate.service.OutboundClient outbound;
    private final ShieldRuleRepository ruleRepo;
    private final RequestLogRepository logRepo;
    private final CircuitBreakerService circuitBreaker;

    @GetMapping
    public List<Project> getUserProjects(Authentication auth) {
        User user = userRepo.findByEmail(auth.getName()).orElseThrow();
        return projectRepo.findByUserId(user.getId());
    }

    @PostMapping
    public synchronized Project createProject(@RequestBody Map<String, String> req, Authentication auth) {
        User user = userRepo.findByEmail(auth.getName()).orElseThrow();
        try { com.pulsegate.service.PublicHealthProbe.parse(req.get("targetUrl")); }
        catch (IllegalArgumentException e) { throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Use a public HTTPS URL without credentials or query"); }
        if (projectRepo.findByUserId(user.getId()).size() >= 10 || projectRepo.count() >= 100) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,"Monitor capacity reached");
        if (req.getOrDefault("name", "").isBlank() || req.get("name").length() > 100) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Project name required (max 100 characters)");
        if (!"SUGGEST".equals(req.getOrDefault("fixMode","SUGGEST")) && com.pulsegate.service.HealingSettings.repository(req.get("healingRepository")) == null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Repository required");
        Project project = Project.builder()
                .user(user)
                .name(req.get("name"))
                .targetUrl(req.get("targetUrl").trim())
                .environment(req.getOrDefault("environment", "PRODUCTION"))
                .fixMode(com.pulsegate.service.HealingSettings.mode(req.getOrDefault("fixMode", "SUGGEST")))
                .healingRepository(com.pulsegate.service.HealingSettings.repository(req.get("healingRepository")))
                .apiKey("pg_" + UUID.randomUUID().toString().replace("-", ""))
                .build();
        Project saved = projectRepo.save(project);

        ShieldRule defaultRule = ShieldRule.builder()
                .project(saved)
                .maxRpm(60)
                .failureThreshold(5)
                .recoveryTimeoutSec(15)
                .build();
        ruleRepo.save(defaultRule);

        return saved;
    }

    @GetMapping("/{projectId}/dashboard")
    public Map<String, Object> getDashboardData(@PathVariable UUID projectId) {
        access.require(projectId);
        List<RequestLog> logs = logRepo.findTop40ByProjectIdOrderByCreatedAtDesc(projectId);
        ShieldRule rule = ruleRepo.findByProjectId(projectId).orElse(new ShieldRule());

        long total = logs.size();
        long blocked = logs.stream().filter(l -> "RATE_LIMITED".equals(l.getActionTaken())).count();
        long fallbacks = logs.stream().filter(l -> "FALLBACK_SERVED".equals(l.getActionTaken())).count();
        double avgLatency = logs.stream().mapToLong(RequestLog::getLatencyMs).average().orElse(0.0);

        Map<String, Object> response = new HashMap<>();
        response.put("totalRequests", total);
        response.put("blockedRequests", blocked);
        response.put("fallbackRequests", fallbacks);
        response.put("avgLatency", Math.round(avgLatency));
        response.put("circuitState", circuitBreaker.getState(projectId));
        response.put("rule", rule);
        response.put("logs", logs);
        return response;
    }

    @PutMapping("/{projectId}/rules")
    public ResponseEntity<?> updateRules(@PathVariable UUID projectId, @RequestBody Map<String, Integer> req) {
        access.require(projectId);
        ShieldRule rule = ruleRepo.findByProjectId(projectId).orElseThrow();
        int rpm = req.getOrDefault("maxRpm", 60);
        int failures = req.getOrDefault("failureThreshold", 5);
        if (rpm < 1 || rpm > 600 || failures < 1 || failures > 100) return ResponseEntity.badRequest().body(Map.of("error", "RPM must be 1–600; failures 1–100"));
        rule.setMaxRpm(rpm);
        rule.setFailureThreshold(failures);
        ruleRepo.save(rule);
        return ResponseEntity.ok(Map.of("message", "Shield rules updated"));
    }

    @PostMapping("/{projectId}/reset-circuit")
    public ResponseEntity<?> resetCircuit(@PathVariable UUID projectId) {
        access.require(projectId);
        circuitBreaker.reset(projectId);
        return ResponseEntity.ok(Map.of("message", "Circuit breaker manually reset to CLOSED"));
    }
}
