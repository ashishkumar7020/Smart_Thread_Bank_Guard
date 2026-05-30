package com.bankguard.repository;

import com.bankguard.database.DatabaseManager;
import com.bankguard.model.Transaction;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TransactionRepository {
    public void save(Connection c, Transaction t) throws SQLException {
        String sql = """
                INSERT INTO transactions(transaction_id,sender_account,receiver_account,amount,hour_of_day,
                is_new_receiver,is_blacklisted_receiver,transactions_last_10min,device_changed,amount_to_balance_ratio,
                risk_score,fraud_verdict,ai_prediction,ai_confidence,risk_level,ai_reason,status,message,device_info,location,created_at)
                VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, t);
            ps.executeUpdate();
        }
    }

    public void save(Transaction t) throws SQLException {
        try (Connection c = DatabaseManager.connection()) {
            save(c, t);
        }
    }

    public List<Transaction> bySender(String account, String filter) throws SQLException {
        String sql = """
                SELECT * FROM transactions
                WHERE sender_account = ? AND (? = '' OR receiver_account LIKE ? OR transaction_id LIKE ? OR status LIKE ? OR ai_prediction LIKE ?)
                ORDER BY created_at DESC LIMIT 300
                """;
        List<Transaction> out = new ArrayList<>();
        String q = filter == null ? "" : filter.trim();
        String like = "%" + q + "%";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, account);
            ps.setString(2, q);
            ps.setString(3, like);
            ps.setString(4, like);
            ps.setString(5, like);
            ps.setString(6, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        }
        return out;
    }

    public List<Transaction> all(String filter, boolean fraudOnly) throws SQLException {
        String sql = """
                SELECT * FROM transactions
                WHERE (? = false OR ai_prediction IN ('FRAUD','SUSPICIOUS','REVIEW') OR risk_level IN ('HIGH','CRITICAL'))
                AND (? = '' OR transaction_id LIKE ? OR sender_account LIKE ? OR receiver_account LIKE ? OR location LIKE ?)
                ORDER BY created_at DESC LIMIT 500
                """;
        List<Transaction> out = new ArrayList<>();
        String q = filter == null ? "" : filter.trim();
        String like = "%" + q + "%";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBoolean(1, fraudOnly);
            ps.setString(2, q);
            ps.setString(3, like);
            ps.setString(4, like);
            ps.setString(5, like);
            ps.setString(6, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        }
        return out;
    }

    public int countRecentSender(String account, LocalDateTime since) throws SQLException {
        String sql = "SELECT COUNT(*) FROM transactions WHERE sender_account = ? AND created_at >= ?";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, account);
            ps.setTimestamp(2, Timestamp.valueOf(since));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public boolean hasReceiver(String sender, String receiver) throws SQLException {
        String sql = "SELECT 1 FROM transactions WHERE sender_account = ? AND receiver_account = ? AND status = 'COMPLETED' LIMIT 1";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, sender);
            ps.setString(2, receiver);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public Stats stats() throws SQLException {
        String sql = """
                SELECT COUNT(*) total,
                       SUM(CASE WHEN ai_prediction='FRAUD' THEN 1 ELSE 0 END) fraud,
                       SUM(CASE WHEN status='BLOCKED' THEN 1 ELSE 0 END) blocked,
                       COALESCE(AVG(ai_confidence),0) confidence,
                       COALESCE(AVG(risk_score),0) risk
                FROM transactions
                """;
        try (Connection c = DatabaseManager.connection(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            if (rs.next()) return new Stats(rs.getInt("total"), rs.getInt("fraud"), rs.getInt("blocked"), rs.getDouble("confidence"), rs.getDouble("risk"));
        }
        return new Stats(0, 0, 0, 0, 0);
    }

    private void bind(PreparedStatement ps, Transaction t) throws SQLException {
        ps.setString(1, t.getTransactionId());
        ps.setString(2, t.getSenderAccount());
        ps.setString(3, t.getReceiverAccount());
        ps.setBigDecimal(4, t.getAmount());
        ps.setInt(5, t.getHourOfDay());
        ps.setBoolean(6, t.isNewReceiver());
        ps.setBoolean(7, t.isBlacklistedReceiver());
        ps.setInt(8, t.getTransactionsLast10min());
        ps.setBoolean(9, t.isDeviceChanged());
        ps.setBigDecimal(10, t.getAmountToBalanceRatio());
        ps.setInt(11, t.getRiskScore());
        ps.setString(12, t.getFraudVerdict());
        ps.setString(13, t.getAiPrediction());
        ps.setInt(14, t.getAiConfidence());
        ps.setString(15, t.getRiskLevel());
        ps.setString(16, t.getAiReason());
        ps.setString(17, t.getStatus());
        ps.setString(18, t.getMessage());
        ps.setString(19, t.getDeviceInfo());
        ps.setString(20, t.getLocation());
        ps.setTimestamp(21, Timestamp.valueOf(t.getCreatedAt() == null ? LocalDateTime.now() : t.getCreatedAt()));
    }

    public Transaction map(ResultSet rs) throws SQLException {
        Transaction t = new Transaction();
        t.setId(rs.getInt("id"));
        t.setTransactionId(rs.getString("transaction_id"));
        t.setSenderAccount(rs.getString("sender_account"));
        t.setReceiverAccount(rs.getString("receiver_account"));
        t.setAmount(rs.getBigDecimal("amount") == null ? BigDecimal.ZERO : rs.getBigDecimal("amount"));
        t.setHourOfDay(rs.getInt("hour_of_day"));
        t.setNewReceiver(rs.getBoolean("is_new_receiver"));
        t.setBlacklistedReceiver(rs.getBoolean("is_blacklisted_receiver"));
        t.setTransactionsLast10min(rs.getInt("transactions_last_10min"));
        t.setDeviceChanged(rs.getBoolean("device_changed"));
        t.setAmountToBalanceRatio(rs.getBigDecimal("amount_to_balance_ratio"));
        t.setRiskScore(rs.getInt("risk_score"));
        t.setFraudVerdict(rs.getString("fraud_verdict"));
        t.setAiPrediction(rs.getString("ai_prediction"));
        t.setAiConfidence(rs.getInt("ai_confidence"));
        t.setRiskLevel(rs.getString("risk_level"));
        t.setAiReason(rs.getString("ai_reason"));
        t.setStatus(rs.getString("status"));
        t.setMessage(rs.getString("message"));
        t.setDeviceInfo(rs.getString("device_info"));
        t.setLocation(rs.getString("location"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) t.setCreatedAt(ts.toLocalDateTime());
        return t;
    }

    public record Stats(int total, int fraud, int blocked, double confidence, double risk) {}
}
