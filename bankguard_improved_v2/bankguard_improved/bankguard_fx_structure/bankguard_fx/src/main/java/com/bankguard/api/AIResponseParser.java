package com.bankguard.api;

import com.bankguard.dto.PredictionDTO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

public class AIResponseParser {
    private final ObjectMapper mapper = new ObjectMapper();

    public PredictionDTO parse(String raw) {
        try {
            String json = extractJson(raw == null ? "" : raw);
            if (json.isBlank()) {
                throw new IllegalArgumentException("No JSON object found in AI response.");
            }
            JsonNode root = mapper.readTree(json);
            PredictionDTO dto = new PredictionDTO();
            int riskScore = firstInt(root, 50, "riskScore", "risk_score");
            String status = normalizeStatus(text(root, "status", ""));
            if (status.isBlank()) status = statusFromScore(riskScore);
            dto.setRiskScore(riskScore);
            dto.setStatus(status);
            String prediction = normalizePrediction(text(root, "prediction", ""));
            dto.setPrediction(prediction.isBlank() ? predictionFromStatus(status) : prediction);
            dto.setRiskLevel(riskLevelFromScore(riskScore));
            String riskLevel = normalizeRiskLevel(text(root, "riskLevel", text(root, "risk_level", "")));
            if (!riskLevel.isBlank()) dto.setRiskLevel(riskLevel);
            dto.setConfidence(firstInt(root, 85, "confidence"));
            dto.setFraudProbability(Math.max(0, Math.min(1, root.path("fraud_probability").asDouble(riskScore / 100.0))));
            List<String> reasons = new ArrayList<>();
            JsonNode arr = root.path("reasons");
            if (arr.isArray()) arr.forEach(n -> reasons.add(n.asText()));
            String reason = text(root, "reason", "");
            if (!reason.isBlank()) reasons.add(reason);
            if (reasons.isEmpty()) reasons.add("AI response did not include detailed reasons.");
            dto.setReasons(reasons);
            return dto;
        } catch (Exception ex) {
            System.err.println("Parser Error: " + ex.getMessage());
            System.err.println("Parser Raw Response: " + trimForLog(raw));
            return PredictionDTO.unavailable("AI response could not be parsed: " + ex.getMessage());
        }
    }

    public String openAiContent(String raw) {
        try {
            JsonNode root = mapper.readTree(raw);
            return root.path("choices").path(0).path("message").path("content").asText(raw);
        } catch (Exception e) {
            return raw;
        }
    }

    public String geminiContent(String raw) {
        try {
            JsonNode root = mapper.readTree(raw);
            return root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText(raw);
        } catch (Exception e) {
            return raw;
        }
    }

    private String text(JsonNode n, String key, String fallback) {
        String value = n.path(key).asText(fallback);
        return value == null || value.isBlank() ? fallback : value;
    }

    private int firstInt(JsonNode root, int fallback, String... keys) {
        for (String key : keys) {
            JsonNode node = root.path(key);
            if (node.isNumber()) return Math.max(0, Math.min(100, node.asInt()));
        }
        return fallback;
    }

    private String normalizeStatus(String status) {
        String s = status == null ? "" : status.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return switch (s) {
            case "GENUINE", "SUSPICIOUS", "HIGH_RISK", "BLOCKED" -> s;
            case "FRAUD" -> "BLOCKED";
            default -> "";
        };
    }

    private String normalizePrediction(String prediction) {
        String p = prediction == null ? "" : prediction.trim().toUpperCase();
        return switch (p) {
            case "GENUINE", "SUSPICIOUS", "FRAUD" -> p;
            default -> "";
        };
    }

    private String normalizeRiskLevel(String riskLevel) {
        String r = riskLevel == null ? "" : riskLevel.trim().toUpperCase();
        return switch (r) {
            case "LOW", "MEDIUM", "HIGH", "CRITICAL" -> r;
            default -> "";
        };
    }

    private String statusFromScore(int score) {
        if (score >= 85) return "BLOCKED";
        if (score >= 61) return "HIGH_RISK";
        if (score >= 31) return "SUSPICIOUS";
        return "GENUINE";
    }

    private String predictionFromStatus(String status) {
        return switch (status) {
            case "BLOCKED" -> "FRAUD";
            case "HIGH_RISK", "SUSPICIOUS" -> "SUSPICIOUS";
            default -> "GENUINE";
        };
    }

    private String riskLevelFromScore(int score) {
        if (score >= 85) return "CRITICAL";
        if (score >= 61) return "HIGH";
        if (score >= 31) return "MEDIUM";
        return "LOW";
    }

    private String extractJson(String raw) {
        String cleaned = raw == null ? "" : raw.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```(?:json)?", "").replaceFirst("```$", "").trim();
        }
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        return start >= 0 && end > start ? cleaned.substring(start, end + 1) : cleaned;
    }

    private String trimForLog(String raw) {
        if (raw == null) return "";
        return raw.length() > 1200 ? raw.substring(0, 1200) + "..." : raw;
    }
}
