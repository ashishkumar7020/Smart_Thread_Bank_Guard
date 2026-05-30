package com.bankguard.dto;

import java.util.ArrayList;
import java.util.List;

public class PredictionDTO {
    private String prediction = "REVIEW";
    private String riskLevel = "MEDIUM";
    private String status = "SUSPICIOUS";
    private int confidence;
    private int riskScore;
    private double fraudProbability;
    private List<String> reasons = new ArrayList<>();

    public static PredictionDTO unavailable(String reason) {
        PredictionDTO dto = new PredictionDTO();
        dto.prediction = "REVIEW";
        dto.riskLevel = "MEDIUM";
        dto.status = "SUSPICIOUS";
        dto.confidence = 0;
        dto.riskScore = 35;
        dto.fraudProbability = 0.0;
        dto.reasons.add(reason);
        return dto;
    }

    public String getPrediction() { return prediction; }
    public void setPrediction(String prediction) { this.prediction = prediction; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getConfidence() { return confidence; }
    public void setConfidence(int confidence) { this.confidence = confidence; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = Math.max(0, Math.min(100, riskScore)); }
    public double getFraudProbability() { return fraudProbability; }
    public void setFraudProbability(double fraudProbability) { this.fraudProbability = fraudProbability; }
    public List<String> getReasons() { return reasons; }
    public void setReasons(List<String> reasons) { this.reasons = reasons; }
    public String getReason() { return joinedReasons(); }
    public void setReason(String reason) {
        this.reasons = new ArrayList<>();
        if (reason != null && !reason.isBlank()) this.reasons.add(reason.trim());
    }
    public String joinedReasons() { return String.join("; ", reasons == null ? List.of() : reasons); }
}
