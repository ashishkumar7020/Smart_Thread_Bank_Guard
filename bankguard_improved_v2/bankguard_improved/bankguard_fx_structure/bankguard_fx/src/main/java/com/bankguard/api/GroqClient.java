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
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class GroqClient implements AIService {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final PromptBuilder prompts = new PromptBuilder();
    private final AIResponseParser parser = new AIResponseParser();

    @Override
    public CompletableFuture<PredictionDTO> analyze(Transaction transaction) {
        if (AppConfig.groqKey().isBlank()) {
            return CompletableFuture.completedFuture(PredictionDTO.unavailable(AppConfig.missingAiMessage()));
        }
        if (AppConfig.aiDebug()) {
            System.out.println("Groq model=" + AppConfig.groqModel());
        }
        return CompletableFuture.supplyAsync(() -> call(transaction, 1));
    }

    private PredictionDTO call(Transaction t, int attempt) {
        try {
            Map<String, Object> payload = Map.of(
                    "model", AppConfig.groqModel(),
                    "temperature", 0.1,
                    "max_tokens", 260,
                    "response_format", Map.of("type", "json_object"),
                    "messages", List.of(
                            Map.of("role", "system", "content", "You are BankGuard AI. Return strict JSON only."),
                            Map.of("role", "user", "content", prompts.build(t))
                    )
            );
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.groq.com/openai/v1/chat/completions"))
                    .timeout(Duration.ofSeconds(25))
                    .header("Authorization", "Bearer " + AppConfig.groqKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (AppConfig.aiDebug()) {
                System.out.println("Groq HTTP Status: " + response.statusCode());
            }
            if (response.statusCode() >= 500 && attempt < 3) return call(t, attempt + 1);
            if (response.statusCode() >= 300) {
                return PredictionDTO.unavailable("Groq API error HTTP " + response.statusCode() + ": " + errorMessage(response.body()));
            }
            return parser.parse(parser.openAiContent(response.body()));
        } catch (Exception ex) {
            if (attempt < 3) return call(t, attempt + 1);
            return PredictionDTO.unavailable("Groq API failure: " + ex.getMessage());
        }
    }

    private String errorMessage(String body) {
        try {
            String message = mapper.readTree(body).path("error").path("message").asText();
            if (message != null && !message.isBlank()) return message;
        } catch (Exception ignored) {
        }
        if (body == null || body.isBlank()) return "No response body.";
        return body.length() > 220 ? body.substring(0, 220) + "..." : body;
    }
}
