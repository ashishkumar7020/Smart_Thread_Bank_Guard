package com.bankguard.repository;

import com.bankguard.database.DatabaseManager;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AuditLogRepository {
    public void log(Integer userId, String action, String ip) {
        String sql = "INSERT INTO audit_logs(user_id,action,ip_address) VALUES(?,?,?)";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (userId == null) ps.setNull(1, Types.INTEGER); else ps.setInt(1, userId);
            ps.setString(2, action);
            ps.setString(3, ip == null ? "local-javafx" : ip);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    public List<AuditItem> recent() throws SQLException {
        List<AuditItem> out = new ArrayList<>();
        String sql = "SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 150";
        try (Connection c = DatabaseManager.connection(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Timestamp ts = rs.getTimestamp("timestamp");
                out.add(new AuditItem(rs.getInt("user_id"), rs.getString("action"), rs.getString("ip_address"), ts == null ? null : ts.toLocalDateTime()));
            }
        }
        return out;
    }

    public record AuditItem(int userId, String action, String ipAddress, LocalDateTime timestamp) {}
}
