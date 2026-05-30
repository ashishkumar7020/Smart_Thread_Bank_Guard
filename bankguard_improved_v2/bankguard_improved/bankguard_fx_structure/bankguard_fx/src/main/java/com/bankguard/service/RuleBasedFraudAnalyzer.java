package com.bankguard.service;

import com.bankguard.dto.PredictionDTO;
import com.bankguard.model.Transaction;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class RuleBasedFraudAnalyzer implements FraudAnalyzer {
    private static final BigDecimal LARGE_AMOUNT = new BigDecimal("50000");
    private static final BigDecimal HIGH_BALANCE_RATIO = new BigDecimal("0.60");

    @Override
    public PredictionDTO analyze(Transaction transaction) {
        int score = 0;
        List<String> reasons = new ArrayList<>();

        if (transaction.getAmount() != null && transaction.getAmount().compareTo(LARGE_AMOUNT) >= 0) {
            score += 25;
            reasons.add("Large transfer amount");
        }
        if (transaction.getTransactionsLast10min() >= 4) {
            score += 20;
            reasons.add("Multiple transfers in the last 10 minutes");
        }
        if (transaction.isNewReceiver()) {
            score += 15;
            reasons.add("Receiver is new for this customer");
        }
        if (transaction.isDeviceChanged()) {
            score += 15;
            reasons.add("Device changed from normal usage");
        }
        if (transaction.isBlacklistedReceiver()) {
            score += 40;
            reasons.add("Receiver is marked as blacklisted");
        }
        if (transaction.getHourOfDay() >= 1 && transaction.getHourOfDay() <= 5) {
            score += 10;
            reasons.add("Unusual late-night transaction time");
        }
        if (transaction.getAmountToBalanceRatio() != null
                && transaction.getAmountToBalanceRatio().compareTo(HIGH_BALANCE_RATIO) >= 0) {
            score += 20;
            reasons.add("Transfer uses a high portion of available balance");
        }

        if (reasons.isEmpty()) {
            reasons.add("No strong fraud rule was triggered");
        }

        PredictionDTO dto = new PredictionDTO();
        dto.setRiskScore(Math.min(100, score));
        dto.setStatus(status(score));
        dto.setFraudProbability(Math.min(1.0, score / 100.0));
        dto.setConfidence(score >= 65 ? 88 : score >= 35 ? 75 : 70);
        dto.setRiskLevel(riskLevel(score));
        dto.setPrediction(prediction(score));
        dto.setReasons(reasons);
        return dto;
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
}
