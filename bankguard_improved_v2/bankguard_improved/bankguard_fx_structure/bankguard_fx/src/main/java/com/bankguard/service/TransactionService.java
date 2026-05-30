package com.bankguard.service;

import com.bankguard.database.DatabaseManager;
import com.bankguard.dto.PredictionDTO;
import com.bankguard.model.Transaction;
import com.bankguard.model.User;
import com.bankguard.repository.AuditLogRepository;
import com.bankguard.repository.FraudAlertRepository;
import com.bankguard.repository.TransactionRepository;
import com.bankguard.repository.UserRepository;
import com.bankguard.security.SessionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.ReentrantLock;

public class TransactionService {
    private static final ExecutorService ALERT_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "fraud-alert-worker");
        thread.setDaemon(true);
        return thread;
    });
    private static final ReentrantLock TRANSFER_LOCK = new ReentrantLock();

    private final TransactionRepository transactions = new TransactionRepository();
    private final UserRepository users = new UserRepository();
    private final FraudAlertRepository alerts = new FraudAlertRepository();
    private final AuditLogRepository audit = new AuditLogRepository();
    private final FraudAnalysisService ai = new FraudAnalysisService();

    public CompletableFuture<Transaction> sendMoney(Transaction t) {
        try {
            validateTransfer(t);
            enrich(t);
            return ai.analyzeAsync(t).thenApply(prediction -> {
                applyPrediction(t, prediction);
                try {
                    persistTransfer(t);
                    User current = SessionManager.currentUser();
                    audit.log(current == null ? null : current.getId(), "TRANSFER " + t.getTransactionId() + " " + t.getStatus(), "local-javafx");
                    return createAlertAsync(t).thenApply(done -> t).join();
                } catch (SQLException ex) {
                    throw new RuntimeException(ex);
                }
            });
        } catch (Exception ex) {
            CompletableFuture<Transaction> failed = new CompletableFuture<>();
            failed.completeExceptionally(ex);
            return failed;
        }
    }

    public void importSeed(Transaction t) throws SQLException {
        if (t.getCreatedAt() == null) t.setCreatedAt(LocalDateTime.now());
        if (t.getAiPrediction() == null || t.getAiPrediction().isBlank()) t.setAiPrediction(t.getFraudVerdict());
        if (t.getRiskLevel() == null || t.getRiskLevel().isBlank()) t.setRiskLevel(levelFromScore(t.getRiskScore()));
        if (t.getAiConfidence() == 0) t.setAiConfidence(Math.min(99, Math.max(35, t.getRiskScore() + 45)));
        transactions.save(t);
    }

    public List<Transaction> customerTransactions(String account, String filter) throws SQLException {
        return transactions.bySender(account, filter);
    }

    public List<Transaction> allTransactions(String filter, boolean fraudOnly) throws SQLException {
        return transactions.all(filter, fraudOnly);
    }

    public TransactionRepository.Stats stats() throws SQLException {
        return transactions.stats();
    }

    private void enrich(Transaction t) {
        LocalDateTime now = LocalDateTime.now();
        t.setTransactionId("TXN" + now.getYear() + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        t.setCreatedAt(now);
        t.setHourOfDay(now.getHour());
        t.setDeviceInfo(blank(t.getDeviceInfo()) ? "JavaFX Desktop" : t.getDeviceInfo().trim());
        t.setLocation(blank(t.getLocation()) ? "Unknown" : t.getLocation().trim());
        t.setMessage(blank(t.getMessage()) ? "Customer initiated transfer" : t.getMessage().trim());
        try {
            BigDecimal balance = users.balance(t.getSenderAccount());
            if (balance.compareTo(BigDecimal.ZERO) <= 0) balance = BigDecimal.ONE;
            t.setAmountToBalanceRatio(t.getAmount().divide(balance, 4, RoundingMode.HALF_UP));
            t.setTransactionsLast10min(transactions.countRecentSender(t.getSenderAccount(), now.minusMinutes(10)));
            t.setNewReceiver(!transactions.hasReceiver(t.getSenderAccount(), t.getReceiverAccount()));
        } catch (SQLException e) {
            t.setAmountToBalanceRatio(BigDecimal.ZERO);
        }
    }

    private void validateTransfer(Transaction t) throws SQLException {
        if (t.getSenderAccount() == null || t.getSenderAccount().isBlank()) {
            throw new IllegalArgumentException("Sender account is missing.");
        }
        if (t.getReceiverAccount() == null || t.getReceiverAccount().isBlank()) {
            throw new IllegalArgumentException("Enter a receiver account number.");
        }
        if (t.getSenderAccount().equalsIgnoreCase(t.getReceiverAccount().trim())) {
            throw new IllegalArgumentException("Sender and receiver account cannot be the same.");
        }
        if (t.getAmount() == null || t.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Enter an amount greater than zero.");
        }
        if (users.findByAccount(t.getSenderAccount()).isEmpty()) {
            throw new IllegalArgumentException("Sender account was not found.");
        }
        if (users.findByAccount(t.getReceiverAccount().trim()).isEmpty()) {
            throw new IllegalArgumentException("Receiver account not found. Try ACC1000000001, ACC1000000002, or another registered customer account.");
        }
        t.setReceiverAccount(t.getReceiverAccount().trim());
    }

    private void applyPrediction(Transaction t, PredictionDTO p) {
        t.setAiPrediction(p.getPrediction());
        t.setAiConfidence(p.getConfidence());
        t.setRiskLevel(p.getRiskLevel());
        t.setAiReason(p.joinedReasons());
        t.setFraudVerdict(p.getPrediction().equals("FRAUD") ? "FRAUD" : p.getPrediction().equals("SUSPICIOUS") ? "SUSPICIOUS" : "GENUINE");
        int score = p.getRiskScore() > 0 ? p.getRiskScore() : (int) Math.round(p.getFraudProbability() * 100);
        if (score == 0 && p.getConfidence() > 0) score = p.getPrediction().equals("FRAUD") ? 90 : p.getPrediction().equals("SUSPICIOUS") ? 65 : 20;
        t.setRiskScore(score);
        boolean block = "BLOCKED".equals(p.getStatus()) || p.getPrediction().equals("FRAUD") || p.getRiskLevel().equals("CRITICAL");
        t.setStatus(block ? "BLOCKED" : "COMPLETED");
        String sourceNote = com.bankguard.config.AppConfig.aiConfigured() ? "Hybrid AI/rule analysis completed" : "AI API not configured; rule-based analysis completed";
        t.setMessage((t.getMessage() == null ? "" : t.getMessage()) + " | " + sourceNote + ": " + p.joinedReasons());
    }

    private void persistTransfer(Transaction t) throws SQLException {
        TRANSFER_LOCK.lock();
        try (Connection c = DatabaseManager.connection()) {
            c.setAutoCommit(false);
            try {
                if ("COMPLETED".equals(t.getStatus())) {
                    debit(c, t.getSenderAccount(), t.getAmount());
                    credit(c, t.getReceiverAccount(), t.getAmount());
                }
                transactions.save(c, t);
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                t.setStatus("BLOCKED");
                if ("GENUINE".equals(t.getFraudVerdict())) t.setFraudVerdict("SUSPICIOUS");
                if ("PENDING".equals(t.getAiPrediction()) || "REVIEW".equals(t.getAiPrediction())) {
                    t.setAiPrediction("SUSPICIOUS");
                }
                t.setRiskLevel(strongerRisk(t.getRiskLevel(), "HIGH"));
                t.setRiskScore(Math.max(t.getRiskScore(), 75));
                String rollbackReason = "Transfer blocked because debit/credit failed: " + ex.getMessage();
                t.setAiReason(appendReason(t.getAiReason(), rollbackReason));
                t.setMessage(appendReason(t.getMessage(), rollbackReason));
                try {
                    transactions.save(c, t);
                    c.commit();
                } catch (SQLException second) {
                    c.rollback();
                    throw second;
                }
            } finally {
                c.setAutoCommit(true);
            }
        } finally {
            TRANSFER_LOCK.unlock();
        }
    }

    private void debit(Connection c, String account, BigDecimal amount) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE users SET balance = balance - ?, updated_at = CURRENT_TIMESTAMP WHERE account_number = ? AND balance >= ? AND is_blocked = false")) {
            ps.setBigDecimal(1, amount);
            ps.setString(2, account);
            ps.setBigDecimal(3, amount);
            if (ps.executeUpdate() == 0) throw new SQLException("Insufficient balance or sender blocked.");
        }
    }

    private void credit(Connection c, String account, BigDecimal amount) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE users SET balance = balance + ?, updated_at = CURRENT_TIMESTAMP WHERE account_number = ? AND is_blocked = false")) {
            ps.setBigDecimal(1, amount);
            ps.setString(2, account);
            if (ps.executeUpdate() == 0) throw new SQLException("Receiver account not found or blocked.");
        }
    }

    private CompletableFuture<Void> createAlertAsync(Transaction t) {
        return CompletableFuture.runAsync(() -> {
            try {
                alerts.create(t.getTransactionId(), alertType(t), t.getAiReason());
            } catch (SQLException ex) {
                t.setAiReason(appendReason(t.getAiReason(), "Alert save failed: " + ex.getMessage()));
            }
        }, ALERT_EXECUTOR);
    }

    private String alertType(Transaction t) {
        if ("BLOCKED".equals(t.getStatus())) return "BLOCKED";
        if ("HIGH".equals(t.getRiskLevel()) || "CRITICAL".equals(t.getRiskLevel()) || t.getRiskScore() >= 65) return "HIGH_RISK";
        if ("SUSPICIOUS".equals(t.getFraudVerdict()) || "SUSPICIOUS".equals(t.getAiPrediction())) return "SUSPICIOUS";
        return "GENUINE";
    }

    private String levelFromScore(int score) {
        if (score >= 85) return "CRITICAL";
        if (score >= 65) return "HIGH";
        if (score >= 35) return "MEDIUM";
        return "LOW";
    }

    private String strongerRisk(String current, String minimum) {
        return riskRank(current) >= riskRank(minimum) ? current : minimum;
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

    private String appendReason(String current, String extra) {
        if (current == null || current.isBlank()) return extra;
        if (current.contains(extra)) return current;
        return current + " | " + extra;
    }

    private boolean blank(String v) {
        return v == null || v.isBlank();
    }
}
