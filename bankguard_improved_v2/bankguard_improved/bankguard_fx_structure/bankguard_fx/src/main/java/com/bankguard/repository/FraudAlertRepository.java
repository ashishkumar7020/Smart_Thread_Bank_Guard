package com.bankguard.repository;

import com.bankguard.database.DatabaseManager;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FraudAlertRepository {
    public void create(String transactionId, String severity, String message) throws SQLException {
        String sql = "INSERT INTO fraud_alerts(transaction_id,severity,alert_message) VALUES(?,?,?)";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, transactionId);
            ps.setString(2, severity);
            ps.setString(3, message);
            ps.executeUpdate();
        }
    }

    public List<AlertItem> recent() throws SQLException {
        List<AlertItem> out = new ArrayList<>();
        String sql = "SELECT * FROM fraud_alerts ORDER BY created_at DESC LIMIT 100";
        try (Connection c = DatabaseManager.connection(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Timestamp ts = rs.getTimestamp("created_at");
                out.add(new AlertItem(rs.getString("transaction_id"), rs.getString("severity"), rs.getString("alert_message"), ts == null ? null : ts.toLocalDateTime()));
            }
        }
        return out;
    }

    public List<AlertItem> recentForAccount(String accountNumber) throws SQLException {
        List<AlertItem> out = new ArrayList<>();
        String sql = """
                SELECT a.* FROM fraud_alerts a
                JOIN transactions t ON t.transaction_id = a.transaction_id
                WHERE t.sender_account = ?
                ORDER BY a.created_at DESC LIMIT 8
                """;
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("created_at");
                    out.add(new AlertItem(rs.getString("transaction_id"), rs.getString("severity"), rs.getString("alert_message"), ts == null ? null : ts.toLocalDateTime()));
                }
            }
        }
        return out;
    }

    public record AlertItem(String transactionId, String severity, String message, LocalDateTime createdAt) {}
}
