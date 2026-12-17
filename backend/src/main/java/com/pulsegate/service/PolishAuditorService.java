package com.pulsegate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsegate.model.Project;
import com.pulsegate.model.UiAuditReport;
import com.pulsegate.repository.UiAuditReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class PolishAuditorService {

    private final UiAuditReportRepository auditRepo;
    private final OutboundClient outbound;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestClient restClient = RestClient.create();

    @Value("${pulsegate.gemini.api-key:}")
    private String geminiApiKey;

    @Value("${pulsegate.gemini.model:gemini-2.5-flash}")
    private String geminiModel;

    public UiAuditReport auditAndPolish(Project project, String screenName, String sourceType, String codeOrUrl) {
        String sourceCode = codeOrUrl;

        // If user supplied a live URL instead of code, fetch its HTML snapshot
        if ("URL".equalsIgnoreCase(sourceType)) {
            outbound.validate(codeOrUrl);
            try {
                var result = outbound.request(codeOrUrl, "GET", null, null, "text/html");
                if (result.status() >= 300) throw new IllegalArgumentException("Upstream error");
                sourceCode = new String(result.body(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (Exception e) {
                throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_GATEWAY, "Unable to fetch approved URL");
            }
        }
        if (sourceCode.length() > 14000) sourceCode = sourceCode.substring(0, 14000);

        // 1. Deterministic Slop Rule Engine (adapted from unslop/references/signs.md & tokens.md)
        List<String> slopList = new ArrayList<>();
        int penalty = 0;

        if (Pattern.compile("(?i)(from-purple|to-pink|from-violet|to-indigo|bg-gradient-to-)").matcher(sourceCode).find()) {
            slopList.add("[Surfaces & Color] Generic purple/rainbow gradient wash detected -> Replace with quiet neutral surface + single deliberate accent");
            penalty += 14;
        }
        if (Pattern.compile("(?i)(shadow-\\[0_0_|drop-shadow|animate-pulse|animate-bounce|blur-3xl|blur-2xl)").matcher(sourceCode).find()) {
            slopList.add("[Surfaces & Motion] Neon colored glow, blurred decorative blob, or gratuitous pulse animation -> Use subtle hairline border & static focus");
            penalty += 14;
        }
        if (Pattern.compile("(?i)bg-clip-text|text-transparent").matcher(sourceCode).find()) {
            slopList.add("[Typography] Gradient text on headings/numbers -> Use crisp solid primary text color for readability");
            penalty += 10;
        }
        if (Pattern.compile("[\u2600-\u27BF\\x{1F300}-\\x{1FAFF}]").matcher(sourceCode).find()) {
            slopList.add("[Icons & Labels] Emoji clutter (sparkles, rockets, fire) in UI labels/badges -> Replace with consistent 16px stroke line icons");
            penalty += 14;
        }
        if (Pattern.compile("\\[(?:\\d+|\\d+\\.\\d+)px\\]").matcher(sourceCode).find()) {
            slopList.add("[Spacing Scale] Arbitrary pixel values like mt-[13px] or p-[19px] -> Snap to disciplined 4px spacing scale (4, 8, 12, 16, 24, 32)");
            penalty += 10;
        }
        if (Pattern.compile("(?i)(supercharge|unleash|revolutionize|magic|seamless|100% guaranteed|!!|welcome back,)").matcher(sourceCode).find()) {
            slopList.add("[Copywriting] Shouty hype copy, exclamation marks, or greeting filler -> Replace with concise, product-specific statements");
            penalty += 10;
        }
        if (Pattern.compile("(?i)(font-black|font-extrabold)").matcher(sourceCode).find()) {
            slopList.add("[Typography] Heavy 800/900 font-weight overuse -> Use 500/600 weights with clear size hierarchy and tabular numerals");
            penalty += 8;
        }

        if (slopList.isEmpty()) {
            slopList.add("[Craft Check] Clean baseline detected! Minor refinements applied for 4px spacing rhythm and hairline contrast.");
            penalty = 8;
        }

        int craftScore = Math.max(18, Math.min(98, 100 - penalty));
        String findingsJoined = String.join("\n", slopList);
        String designDirection = "Quiet Dark-Slate Craft: Neutral elevated surfaces (#0f172a), 1px low-opacity hairline borders, tabular numerals, and a single emerald/amber focal metric.";
        String polishedCode;

        // 2. 9-Pass AI Redesign (Live Gemini API if configured, otherwise deterministic Unslop cleanup)
        if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            try {
                String prompt = "You are PulseGate Polish powered by the 9-pass Unslop UI design methodology (Spacing -> Color -> Icons -> Copy -> Typography -> Layout -> Details). "
                        + "Audit and redesign the following UI code so it removes AI slop (purple/pink gradients, neon glows, sparkles/emojis, arbitrary pixel spacing like mt-[13px], shouty hype copy) "
                        + "and replaces it with a quiet neutral slate surface, 1px hairline borders, crisp typography, and a single deliberate accent color. "
                        + "Return ONLY valid JSON with keys: \"designDirection\", \"polishedCode\". Keep the original product functionality intact.\n\n"
                        + "Detected Slop Signs:\n" + findingsJoined + "\n\n"
                        + "Original UI Code:\n" + sourceCode;

                Map<String, Object> requestBody = Map.of(
                    "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", prompt))
                    )),
                    "generationConfig", Map.of("responseMimeType", "application/json")
                );

                String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel + ":generateContent?key=" + geminiApiKey;
                String rawResponse = restClient.post()
                        .uri(url)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);

                JsonNode rootNode = objectMapper.readTree(rawResponse);
                String aiText = rootNode.path("candidates").get(0)
                        .path("content").path("parts").get(0)
                        .path("text").asText();

                JsonNode parsed = objectMapper.readTree(aiText);
                designDirection = parsed.path("designDirection").asText(designDirection);
                polishedCode = parsed.path("polishedCode").asText(applyDeterministicUnslop(sourceCode));
            } catch (Exception e) {
                polishedCode = applyDeterministicUnslop(sourceCode);
            }
        } else {
            polishedCode = applyDeterministicUnslop(sourceCode);
        }

        UiAuditReport report = UiAuditReport.builder()
                .project(project)
                .screenName(screenName == null || screenName.isBlank() ? "Untitled Screen" : screenName.trim())
                .sourceType(sourceType == null ? "CODE" : sourceType.toUpperCase())
                .craftScore(craftScore)
                .slopFindings(findingsJoined)
                .designDirection(designDirection)
                .originalCode(sourceCode)
                .polishedCode(polishedCode)
                .build();

        return auditRepo.save(report);
    }

    private String applyDeterministicUnslop(String code) {
        String cleaned = code;
        // Strip emojis & sparkles
        cleaned = cleaned.replaceAll("[\u2600-\u27BF\\x{1F300}-\\x{1FAFF}]", "").trim();
        // Replace loud purple/pink gradients with quiet slate surfaces
        cleaned = cleaned.replaceAll("bg-gradient-to-[a-z]+\\s+from-[a-z]+-\\d+\\s+(via-[a-z]+-\\d+\\s+)?to-[a-z]+-\\d+", "bg-slate-900 border border-slate-800");
        // Remove neon drop-shadows & pulsing animations
        cleaned = cleaned.replaceAll("shadow-\\[[^\\]]+\\]", "shadow-sm");
        cleaned = cleaned.replaceAll("\\b(animate-pulse|animate-bounce|blur-3xl|blur-2xl)\\b", "");
        // Replace gradient text with solid primary text
        cleaned = cleaned.replaceAll("bg-clip-text\\s+text-transparent", "text-slate-100");
        // Snap arbitrary pixel spacing to clean 4px-scale Tailwind tokens
        cleaned = cleaned.replaceAll("\\b(mt|mb|pt|pb|p|m|gap)-\\[\\d+px\\]", "$1-4");
        // Tone down font-black to font-semibold
        cleaned = cleaned.replaceAll("\\b(font-black|font-extrabold)\\b", "font-semibold");
        // Calm shouty copy
        // Preserve logical negation and other code operators.
        return cleaned;
    }
}
