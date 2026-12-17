package com.pulsegate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsegate.model.AiDiagnosis;
import com.pulsegate.model.IncidentMemory;
import com.pulsegate.model.Project;
import com.pulsegate.repository.AiDiagnosisRepository;
import com.pulsegate.repository.IncidentMemoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GeminiDoctorService {

    private final AiDiagnosisRepository diagnosisRepo;
    private final IncidentMemoryRepository memoryRepo;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestClient restClient = createClient();
    private static RestClient createClient() {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000); factory.setReadTimeout(20000);
        return RestClient.builder().requestFactory(factory).build();
    }

    @Value("${pulsegate.gemini.api-key:}")
    private String geminiApiKey;

    @Value("${pulsegate.gemini.model:gemini-2.5-flash}")
    private String geminiModel;

    public AiDiagnosis diagnoseIssue(Project project, Long alertId, String contextText) {
        String rootCause;
        String probableLayer;
        String recommendedFix;
        String preventionTip;

        List<IncidentMemory> pastMemories = memoryRepo.findByProjectIdOrderByCreatedAtDesc(project.getId());
        String memoryContext = pastMemories.stream()
                .filter(m -> !Boolean.TRUE.equals(m.getSecretDetected()))
                .filter(m -> m.getExpiresAt() == null || m.getExpiresAt().isAfter(java.time.LocalDateTime.now()))
                .limit(3)
                .map(m -> "- [" + m.getCategory() + "] " + m.getTitle() + ": " + m.getContent())
                .collect(Collectors.joining("\n"));

        if (contextText.contains("HEALTH_SSL_EXPIRY")) {
            rootCause = "The monitored HTTPS certificate is approaching its expiry date.";
            probableLayer = "TLS / Hosting configuration";
            recommendedFix = "Renew the certificate with your hosting provider and verify the certificate chain on the public hostname.";
            preventionTip = "Enable certificate auto-renewal and check its expiry after deployment.";
        } else if (contextText.contains("HEALTH_UNAVAILABLE")) {
            rootCause = "A public HTTPS probe did not receive a healthy response. The exact application cause is unknown without server logs.";
            probableLayer = "DNS / TLS / Hosting / HTTP endpoint";
            recommendedFix = "Check DNS, TLS validity, hosting status and server logs. Confirm the monitored endpoint supports HEAD and does not require authentication.";
            preventionTip = "Expose an authorized public health endpoint and monitor from multiple locations before declaring an outage.";
        } else if (contextText.contains("HEALTH_LATENCY")) {
            rootCause = "The public probe exceeded the latency threshold. DNS, TLS, network, cold starts or application processing may contribute.";
            probableLayer = "Public HTTPS endpoint";
            recommendedFix = "Compare repeated HEAD checks with server-side traces and hosting metrics before changing code.";
            preventionTip = "Track response time trends and verify cold starts, network delays and backend traces separately.";
        } else if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            try {
                String prompt = "You are PulseGate Doctor, a senior Principal Site Reliability Engineer and Java/Full-Stack Debugger. "
                        + "Analyze the following production telemetry alert, error log, or code snippet and return ONLY valid JSON with exact keys: "
                        + "\"rootCause\", \"probableLayer\", \"recommendedFix\", \"preventionTip\". "
                        + "Keep explanations crisp, actionable, and provide a clean code snippet in \"recommendedFix\".\n\n"
                        + (memoryContext.isBlank() ? "" : "Prior Project Incident Memory:\n" + memoryContext + "\n\n")
                        + "Input Context:\n" + contextText;

                Map<String, Object> requestBody = Map.of(
                    "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", prompt))
                    )),
                    "generationConfig", Map.of("responseMimeType", "application/json")
                );

                String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel + ":generateContent";
                String rawResponse = restClient.post()
                        .uri(url)
                        .header("x-goog-api-key", geminiApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);

                JsonNode rootNode = objectMapper.readTree(rawResponse);
                String aiText = rootNode.path("candidates").get(0)
                        .path("content").path("parts").get(0)
                        .path("text").asText();

                JsonNode parsed = objectMapper.readTree(aiText);
                rootCause = parsed.path("rootCause").asText("Unidentified runtime bottleneck.");
                probableLayer = parsed.path("probableLayer").asText("Application / Upstream API Layer");
                recommendedFix = parsed.path("recommendedFix").asText("// Add timeout and null-safety checks");
                preventionTip = parsed.path("preventionTip").asText("Enable circuit breakers and structured logging.");
            } catch (Exception e) {
                rootCause = "AI Live Call Fallback: Upstream service latency or unhandled exception exceeded threshold.";
                probableLayer = "Backend Controller / Database Connection Pool";
                recommendedFix = "// Add explicit query timeout & connection pooling\n@Transactional(timeout = 3)\npublic ResponseEntity<?> handleRequest() {\n    // Validate inputs & return graceful fallback\n}";
                preventionTip = "Set GEMINI_API_KEY in environment variables for live LLM diagnosis, and keep PulseGate Circuit Breaker active.";
            }
        } else {
            boolean isLatency = contextText.toLowerCase().contains("latency") || contextText.toLowerCase().contains("slow");
            if (isLatency) {
                rootCause = "Sudden response time spike indicates database query contention (missing index / N+1 query) or synchronous blocking I/O under load.";
                probableLayer = "Database / ORM Query Layer";
                recommendedFix = "// 1. Add composite index on frequently queried columns\nCREATE INDEX idx_lookup ON orders(user_id, created_at DESC);\n\n// 2. Use JOIN FETCH or pagination to prevent N+1 queries\n@Query(\"SELECT o FROM Order o JOIN FETCH o.items WHERE o.userId = :uid\")";
                preventionTip = "Configure HikariCP max-pool-size, cache read-heavy endpoints in Redis, and monitor p95 latency alerts.";
            } else {
                rootCause = "Unhandled runtime exception or upstream 5xx failure caused by missing null/boundary validation or downstream service timeout.";
                probableLayer = "REST Controller / External Service Client";
                recommendedFix = "try {\n    return ResponseEntity.ok(upstreamService.fetchData(id));\n} catch (ResourceAccessException | NullPointerException ex) {\n    log.error(\"Upstream failure: {}\", ex.getMessage());\n    return ResponseEntity.status(503).body(Map.of(\"error\", \"Graceful fallback served\"));\n}";
                preventionTip = "Add global @RestControllerAdvice exception handlers and configure strict RestClient read/connect timeouts.";
            }
        }

        AiDiagnosis diagnosis = AiDiagnosis.builder()
                .project(project)
                .alertId(alertId)
                .inputContext(contextText)
                .rootCause(rootCause)
                .probableLayer(probableLayer)
                .recommendedFix(recommendedFix)
                .preventionTip(preventionTip)
                .build();

        return diagnosisRepo.save(diagnosis);
    }
}
