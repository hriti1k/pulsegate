package com.pulsegate.controller;

import com.pulsegate.model.Project;
import com.pulsegate.model.RequestLog;
import com.pulsegate.model.ShieldRule;
import com.pulsegate.repository.ProjectRepository;
import com.pulsegate.repository.RequestLogRepository;
import com.pulsegate.repository.ShieldRuleRepository;
import com.pulsegate.service.AnomalyDetectionService;
import com.pulsegate.service.CircuitBreakerService;
import com.pulsegate.service.RateLimiterService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.util.UUID;

@RestController
@RequestMapping("/proxy/{projectId}")
@RequiredArgsConstructor
public class ProxyController {

    private final ProjectRepository projectRepo;
    private final ShieldRuleRepository ruleRepo;
    private final RequestLogRepository logRepo;
    private final RateLimiterService rateLimiter;
    private final CircuitBreakerService circuitBreaker;
    private final AnomalyDetectionService anomalyService;
    private final com.pulsegate.service.OutboundClient outbound;
    private final com.pulsegate.security.ProjectAccess access;

    @RequestMapping({"", "/**"})
    public ResponseEntity<?> handleProxyRequest(
            @PathVariable UUID projectId,
            HttpServletRequest request,
            @RequestBody(required = false) byte[] body) {

        long startTime = System.currentTimeMillis();
        String clientIp = request.getRemoteAddr();
        String method = request.getMethod();
        String subPath = request.getRequestURI().substring(("/proxy/" + projectId).length());
        if (subPath.isEmpty()) subPath = "/";

        Project project = projectRepo.findById(projectId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND));
        String key = request.getHeader("X-PulseGate-Key");
        if (key == null || !java.security.MessageDigest.isEqual(key.getBytes(java.nio.charset.StandardCharsets.UTF_8), project.getApiKey().getBytes(java.nio.charset.StandardCharsets.UTF_8))) return ResponseEntity.status(401).body(java.util.Map.of("error", "Missing or invalid gateway key"));
        if (!outbound.isApprovedHost(project.getTargetUrl())) return ResponseEntity.status(403).body(java.util.Map.of("error", "Website monitoring is available; gateway forwarding requires operator-approved host"));
        if (subPath.length() > 180 || (request.getQueryString() != null && request.getQueryString().length() > 2000)) return ResponseEntity.badRequest().body(java.util.Map.of("error", "Path or query too long"));
        String simDelay = request.getHeader("X-PulseGate-Sim-Delay");
        String simCrash = request.getHeader("X-PulseGate-Sim-Crash");
        boolean realTraffic = simDelay == null && simCrash == null && request.getHeader("X-PulseGate-Simulation") == null;
        if (!realTraffic) access.require(projectId);
        ShieldRule rule = ruleRepo.findByProjectId(projectId)
                .orElse(new ShieldRule());

        if (!rateLimiter.isAllowed(projectId, clientIp, rule.getMaxRpm())) {
            saveLog(project, subPath, method, clientIp, realTraffic, 429, startTime, "RATE_LIMITED", "Max RPM (" + rule.getMaxRpm() + ") exceeded");
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"error\":\"Too Many Requests - Blocked by PulseGate Shield\"}");
        }

        if ("OPEN".equals(circuitBreaker.getState(projectId))) {
            saveLog(project, subPath, method, clientIp, realTraffic, 503, startTime, "FALLBACK_SERVED", "Circuit Breaker OPEN - Auto-Healing Fallback");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(rule.getFallbackMessage());
        }

        if (!java.util.Set.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS").contains(method)) return ResponseEntity.status(405).build();
        try {
            if (simDelay != null) {
                Thread.sleep(Math.max(0, Math.min(2000, Long.parseLong(simDelay))));
            }
            if ("true".equalsIgnoreCase(simCrash)) {
                throw new RuntimeException("Simulated Upstream 500 Internal Server Error (NullPointerException at OrderService.java:142)");
            }

            String targetEndpoint = project.getTargetUrl().replaceAll("/$", "") + subPath + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
            var response = outbound.request(targetEndpoint, method, body, request.getContentType(), request.getHeader("Accept"));
            if (response.status() >= 500) circuitBreaker.recordFailure(projectId, rule.getFailureThreshold(), rule.getRecoveryTimeoutSec());
            else circuitBreaker.recordSuccess(projectId);
            saveLog(project, subPath, method, clientIp, realTraffic, response.status(), startTime, response.status() >= 500 ? "ERROR_FORWARDING" : "ALLOWED", null);
            if (simDelay != null || response.status() >= 500) anomalyService.analyzeProjectLogs(project);
            // Only JSON and plain text are served inline. Other content is downloaded, not executed on the gateway origin.
            MediaType type;
            try { type = MediaType.parseMediaType(response.contentType()); } catch (Exception e) { type = MediaType.APPLICATION_OCTET_STREAM; }
            boolean safe = MediaType.APPLICATION_JSON.includes(type) || MediaType.TEXT_PLAIN.includes(type) || type.getSubtype().endsWith("+json");
            var result = ResponseEntity.status(response.status()).contentType(safe ? type : MediaType.APPLICATION_OCTET_STREAM).header("X-Content-Type-Options", "nosniff");
            if (!safe) result.header("Content-Disposition", "attachment");
            return result.body(response.body());

        } catch (Exception ex) {
            circuitBreaker.recordFailure(projectId, rule.getFailureThreshold(), rule.getRecoveryTimeoutSec());
            saveLog(project, subPath, method, clientIp, realTraffic, 502, startTime, "ERROR_FORWARDING", "Upstream request failed");
            anomalyService.analyzeProjectLogs(project);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of("error", "Upstream server error"));
        }
    }

    private void saveLog(Project project, String endpoint, String method, String ip, boolean realTraffic,
                         int status, long startTime, String action, String error) {
        long latency = System.currentTimeMillis() - startTime;
        RequestLog log = RequestLog.builder()
                .project(project)
                .endpoint(endpoint)
                .httpMethod(method)
                .clientIp(ip)
                .statusCode(status)
                .latencyMs(latency)
                .actionTaken(action)
                .errorDetail(error)
                .realTraffic(realTraffic)
                .build();
        logRepo.save(log);
    }
}
