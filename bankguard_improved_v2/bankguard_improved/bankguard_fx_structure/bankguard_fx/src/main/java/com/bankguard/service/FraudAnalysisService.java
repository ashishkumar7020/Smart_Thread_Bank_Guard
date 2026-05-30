package com.bankguard.service;

import com.bankguard.api.AIService;
import com.bankguard.api.GeminiClient;
import com.bankguard.api.GroqClient;
import com.bankguard.api.OpenAIClient;
import com.bankguard.config.AppConfig;
import com.bankguard.dto.PredictionDTO;
import com.bankguard.model.Transaction;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class FraudAnalysisService {
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3, task -> {
        Thread thread = new Thread(task, "fraud-analysis-worker");
        thread.setDaemon(true);
        return thread;
    });

    private final AIService client = createClient();
    private final FraudAnalyzer rules = new RuleBasedFraudAnalyzer();

    private AIService createClient() {
        return switch (AppConfig.aiProvider()) {
            case "GEMINI" -> new GeminiClient();
            case "GROQ" -> new GroqClient();
            default -> new OpenAIClient();
        };
    }

    public CompletableFuture<PredictionDTO> analyzeAsync(Transaction transaction) {
        if (AppConfig.aiDebug()) {
            System.out.println("FraudAnalysisService provider=" + AppConfig.aiProvider());
        }
        CompletableFuture<PredictionDTO> ruleFuture = CompletableFuture.supplyAsync(() -> rules.analyze(transaction), EXECUTOR);
        CompletableFuture<PredictionDTO> aiFuture = client.analyze(transaction)
                .orTimeout(Duration.ofSeconds(35).toMillis(), TimeUnit.MILLISECONDS)
                .exceptionally(ex -> PredictionDTO.unavailable("AI analysis timed out or failed: " + ex.getMessage()));

        return ruleFuture.thenCombineAsync(aiFuture, this::combine, EXECUTOR);
    }

    private PredictionDTO combine(PredictionDTO rule, PredictionDTO ai) {
        if (aiUnavailable(ai)) {
            rule.getReasons().add("AI unavailable; rule-based decision used");
            return rule;
        }

        int ruleScore = rule.getRiskScore() > 0 ? rule.getRiskScore() : (int) Math.round(rule.getFraudProbability() * 100);
        int aiScore = ai.getRiskScore() > 0 ? ai.getRiskScore() : (int) Math.round(ai.getFraudProbability() * 100);
        int combinedScore = Math.max(ruleScore, (int) Math.round((aiScore * 0.65) + (ruleScore * 0.35)));

        PredictionDTO combined = new PredictionDTO();
        combined.setRiskScore(combinedScore);
        combined.setStatus(strongerStatus(ai.getStatus(), status(combinedScore)));
        combined.setFraudProbability(Math.min(1.0, combinedScore / 100.0));
        combined.setConfidence(Math.max(ai.getConfidence(), rule.getConfidence()));
        combined.setPrediction(strongerPrediction(ai.getPrediction(), prediction(combinedScore)));
        combined.setRiskLevel(strongerRisk(ai.getRiskLevel(), riskLevel(combinedScore)));

        List<String> reasons = new ArrayList<>();
        reasons.add("Hybrid fraud check: rule score " + ruleScore + ", AI score " + aiScore);
        reasons.addAll(rule.getReasons());
        reasons.addAll(ai.getReasons());
        combined.setReasons(reasons);
        return combined;
    }

    private boolean aiUnavailable(PredictionDTO ai) {
        return ai.getConfidence() == 0 && ("REVIEW".equals(ai.getPrediction()) || "PENDING".equals(ai.getPrediction()));
    }

    private String prediction(int score) {
        if (score >= 85) return "FRAUD";
        if (score >= 35) return "SUSPICIOUS";
        return "GENUINE";
    }

    private String status(int score) {
        if (score >= 85) return "BLOCKED";
        if (score >= 61) return "HIGH_RISK";
        if (score >= 31) return "SUSPICIOUS";
        return "GENUINE";
    }

    private String riskLevel(int score) {
        if (score >= 85) return "CRITICAL";
        if (score >= 65) return "HIGH";
        if (score >= 35) return "MEDIUM";
        return "LOW";
    }

    private String strongerPrediction(String a, String b) {
        return predictionRank(a) >= predictionRank(b) ? a : b;
    }

    private int predictionRank(String prediction) {
        return switch (prediction == null ? "" : prediction) {
            case "FRAUD" -> 3;
            case "SUSPICIOUS" -> 2;
            case "GENUINE" -> 1;
            default -> 0;
        };
    }

    private String strongerRisk(String a, String b) {
        return riskRank(a) >= riskRank(b) ? a : b;
    }

    private String strongerStatus(String a, String b) {
        return statusRank(a) >= statusRank(b) ? a : b;
    }

    private int statusRank(String status) {
        return switch (status == null ? "" : status) {
            case "BLOCKED" -> 4;
            case "HIGH_RISK" -> 3;
            case "SUSPICIOUS" -> 2;
            case "GENUINE" -> 1;
            default -> 0;
        };
    }

    private int riskRank(String risk) {
        return switch (risk == null ? "" : risk) {
            case "CRITICAL" -> 4;
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            case "LOW" -> 1;
            default -> 0;
        };
    }
}
