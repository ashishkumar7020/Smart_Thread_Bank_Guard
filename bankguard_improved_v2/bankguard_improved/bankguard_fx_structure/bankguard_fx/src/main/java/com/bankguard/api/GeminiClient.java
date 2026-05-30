package com.bankguard.api;

import com.bankguard.config.AppConfig;
import com.bankguard.dto.PredictionDTO;
import com.bankguard.model.Transaction;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class GeminiClient implements AIService {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final PromptBuilder prompts = new PromptBuilder();
    private final AIResponseParser parser = new AIResponseParser();

    @Override
    public CompletableFuture<PredictionDTO> analyze(Transaction transaction) {
        if (AppConfig.geminiKey().isBlank()) {
            return CompletableFuture.completedFuture(PredictionDTO.unavailable(AppConfig.missingAiMessage()));
        }
        debug("Active AI provider: " + AppConfig.aiProvider());
        debug("Configured Gemini model: " + AppConfig.geminiModel());
        return CompletableFuture.supplyAsync(() -> call(transaction, 1));
    }

    private PredictionDTO call(Transaction t, int attempt) {
        List<String> failures = new ArrayList<>();
        for (String model : candidateModels()) {
            PredictionDTO structured = callModel(t, model, true, attempt);
            if (usable(structured)) return structured;
            failures.add(structured.joinedReasons());

            PredictionDTO simple = callModel(t, model, false, attempt);
            if (usable(simple)) return simple;
            failures.add(simple.joinedReasons());
        }
        return PredictionDTO.unavailable("Gemini unavailable after safe retries: " + String.join(" | ", failures));
    }

    private PredictionDTO callModel(Transaction t, String model, boolean structured, int attempt) {
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent"
                    .formatted(model);
            debug("Gemini Endpoint: " + url);
            debug("Gemini Request Mode: " + (structured ? "structured-json" : "simple-json"));
            Map<String, Object> payload = Map.of(
                    "contents", List.of(Map.of(
                            "role", "user",
                            "parts", List.of(Map.of("text", prompts.build(t)))
                    )),
                    "generationConfig", generationConfig(structured)
            );
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(25))
                    .header("x-goog-api-key", AppConfig.geminiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            debug("Gemini Model: " + model);
            debug("Gemini HTTP Status: " + response.statusCode());
            debug("Gemini Raw Response: " + trimForLog(response.body()));
            if (response.statusCode() >= 500 && attempt < 2) return callModel(t, model, structured, attempt + 1);
            if (response.statusCode() >= 300) {
                return PredictionDTO.unavailable("Gemini " + model + " HTTP " + response.statusCode() + ": " + errorMessage(response.body()));
            }
            PredictionDTO parsed = parser.parse(parser.geminiContent(response.body()));
            if (!usable(parsed)) {
                debug("Gemini parsed response was not usable: " + parsed.joinedReasons());
            }
            return parsed;
        } catch (Exception ex) {
            System.err.println("Gemini API failure for model attempt: " + ex.getMessage());
            if (attempt < 2) return callModel(t, model, structured, attempt + 1);
            return PredictionDTO.unavailable("Gemini API failure using " + model + ": " + ex.getMessage());
        }
    }

    private Map<String, Object> generationConfig(boolean structured) {
        if (!structured) {
            return Map.of("temperature", 0.1, "maxOutputTokens", 220);
        }
        return Map.of(
                "temperature", 0.1,
                "maxOutputTokens", 220,
                "responseMimeType", "application/json",
                "responseSchema", Map.of(
                        "type", "OBJECT",
                        "properties", Map.of(
                                "riskScore", Map.of("type", "INTEGER"),
                                "status", Map.of("type", "STRING"),
                                "prediction", Map.of("type", "STRING"),
                                "riskLevel", Map.of("type", "STRING"),
                                "confidence", Map.of("type", "INTEGER"),
                                "reason", Map.of("type", "STRING")
                        ),
                        "required", List.of("riskScore", "status", "reason")
                )
        );
    }

    private List<String> candidateModels() {
        Set<String> models = new LinkedHashSet<>();
        models.add(AppConfig.geminiModel());
        models.add("gemini-2.0-flash-lite");
        models.add("gemini-2.0-flash");
        models.add("gemini-1.5-flash");
        models.add("gemini-1.5-pro");
        return models.stream().filter(m -> m != null && !m.isBlank()).toList();
    }

    private boolean usable(PredictionDTO dto) {
        return dto != null && dto.getConfidence() > 0 && !"REVIEW".equals(dto.getPrediction());
    }

    private String errorMessage(String body) {
        try {
            String message = mapper.readTree(body).path("error").path("message").asText();
            if (message != null && !message.isBlank()) return message;
        } catch (Exception ignored) {
        }
        if (body == null || body.isBlank()) return "No response body from Gemini.";
        return body.length() > 220 ? body.substring(0, 220) + "..." : body;
    }

    private String trimForLog(String body) {
        if (body == null) return "";
        return body.length() > 1800 ? body.substring(0, 1800) + "..." : body;
    }

    private void debug(String message) {
        if (AppConfig.aiDebug()) {
            System.out.println(message);
        }
    }
}
