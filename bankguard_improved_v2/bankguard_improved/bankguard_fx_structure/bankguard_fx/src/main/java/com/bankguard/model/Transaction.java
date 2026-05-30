package com.bankguard.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Transaction {
    private int id;
    private String transactionId;
    private String senderAccount;
    private String receiverAccount;
    private BigDecimal amount = BigDecimal.ZERO;
    private int hourOfDay;
    private boolean newReceiver;
    private boolean blacklistedReceiver;
    private int transactionsLast10min;
    private boolean deviceChanged;
    private BigDecimal amountToBalanceRatio = BigDecimal.ZERO;
    private int riskScore;
    private String fraudVerdict = "GENUINE";
    private String aiPrediction = "PENDING";
    private int aiConfidence;
    private String riskLevel = "LOW";
    private String aiReason = "";
    private String status = "PENDING";
    private String message = "";
    private String deviceInfo = "";
    private String location = "";
    private LocalDateTime createdAt;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }
    public String getSenderAccount() { return senderAccount; }
    public void setSenderAccount(String senderAccount) { this.senderAccount = senderAccount; }
    public String getReceiverAccount() { return receiverAccount; }
    public void setReceiverAccount(String receiverAccount) { this.receiverAccount = receiverAccount; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public int getHourOfDay() { return hourOfDay; }
    public void setHourOfDay(int hourOfDay) { this.hourOfDay = hourOfDay; }
    public boolean isNewReceiver() { return newReceiver; }
    public void setNewReceiver(boolean newReceiver) { this.newReceiver = newReceiver; }
    public boolean isBlacklistedReceiver() { return blacklistedReceiver; }
    public void setBlacklistedReceiver(boolean blacklistedReceiver) { this.blacklistedReceiver = blacklistedReceiver; }
    public int getTransactionsLast10min() { return transactionsLast10min; }
    public void setTransactionsLast10min(int transactionsLast10min) { this.transactionsLast10min = transactionsLast10min; }
    public boolean isDeviceChanged() { return deviceChanged; }
    public void setDeviceChanged(boolean deviceChanged) { this.deviceChanged = deviceChanged; }
    public BigDecimal getAmountToBalanceRatio() { return amountToBalanceRatio; }
    public void setAmountToBalanceRatio(BigDecimal amountToBalanceRatio) { this.amountToBalanceRatio = amountToBalanceRatio; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
    public String getFraudVerdict() { return fraudVerdict; }
    public void setFraudVerdict(String fraudVerdict) { this.fraudVerdict = fraudVerdict; }
    public String getAiPrediction() { return aiPrediction; }
    public void setAiPrediction(String aiPrediction) { this.aiPrediction = aiPrediction; }
    public int getAiConfidence() { return aiConfidence; }
    public void setAiConfidence(int aiConfidence) { this.aiConfidence = aiConfidence; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public String getAiReason() { return aiReason; }
    public void setAiReason(String aiReason) { this.aiReason = aiReason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getDeviceInfo() { return deviceInfo; }
    public void setDeviceInfo(String deviceInfo) { this.deviceInfo = deviceInfo; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getFraudClassification() {
        if ("BLOCKED".equals(status)) return "BLOCKED";
        if ("HIGH".equals(riskLevel) || "CRITICAL".equals(riskLevel) || riskScore >= 61) return "HIGH_RISK";
        if ("SUSPICIOUS".equals(fraudVerdict) || "SUSPICIOUS".equals(aiPrediction) || riskScore >= 31) return "SUSPICIOUS";
        return "GENUINE";
    }
}
