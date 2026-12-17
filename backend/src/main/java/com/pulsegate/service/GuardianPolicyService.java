package com.pulsegate.service;

import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class GuardianPolicyService {

    private static final List<Pattern> SECRET_PATTERNS = List.of(
        Pattern.compile("(?i)(api[_-]?key|apikey|secret|password|passwd|access[_-]?token|auth[_-]?token|private[_-]?key)\\s*[:=]\\s*['\"]?[A-Za-z0-9_\\-\\.]{8,}"),
        Pattern.compile("AIza[0-9A-Za-z\\-_]{35}"),
        Pattern.compile("sk-[A-Za-z0-9]{20,}"),
        Pattern.compile("ghp_[A-Za-z0-9]{30,}"),
        Pattern.compile("Bearer\\s+eyJ[A-Za-z0-9\\-_]+\\.[A-Za-z0-9\\-_]+")
    );

    public void validateSafeWorkspacePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            throw new IllegalArgumentException("File path cannot be empty.");
        }
        String normalized = rawPath.trim().replace("\\", "/");
        if (normalized.startsWith("/") || normalized.matches("^[A-Za-z]:.*")) {
            throw new IllegalArgumentException("Security Policy Denied: Absolute paths are blocked.");
        }
        Path p = Paths.get(normalized);
        for (Path part : p) {
            String segment = part.toString();
            if (segment.equals("..") || segment.equals(".")) {
                throw new IllegalArgumentException("Security Policy Denied: Path traversal ('..') is blocked.");
            }
            if (segment.startsWith(".")) {
                throw new IllegalArgumentException("Security Policy Denied: Hidden/system paths (" + segment + ") are protected.");
            }
        }
    }

    public String detectSecrets(String text) {
        if (text == null || text.isBlank()) return null;
        List<String> findings = new ArrayList<>();

        if (SECRET_PATTERNS.get(0).matcher(text).find()) {
            findings.add("Hardcoded credential/secret assignment detected");
        }
        if (SECRET_PATTERNS.get(1).matcher(text).find()) {
            findings.add("Google/Gemini API Key pattern (AIza...) detected");
        }
        if (SECRET_PATTERNS.get(2).matcher(text).find()) {
            findings.add("OpenAI/Stripe Secret Key pattern (sk-...) detected");
        }
        if (SECRET_PATTERNS.get(3).matcher(text).find()) {
            findings.add("GitHub Personal Access Token (ghp_...) detected");
        }
        if (SECRET_PATTERNS.get(4).matcher(text).find()) {
            findings.add("Hardcoded JWT Bearer Token detected");
        }

        return findings.isEmpty() ? null : String.join(" | ", findings);
    }
}
