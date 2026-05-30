package com.bankguard.repository;

import com.bankguard.database.DatabaseManager;
import com.bankguard.model.User;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UserRepository {
    public Optional<User> findByEmail(String email) throws SQLException {
        String sql = "SELECT * FROM users WHERE email = ?";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<User> findByAccount(String account) throws SQLException {
        String sql = "SELECT * FROM users WHERE account_number = ?";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, account);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<User> searchCustomers(String query) throws SQLException {
        String sql = """
                SELECT * FROM users
                WHERE role = 'CUSTOMER' AND (? = '' OR full_name LIKE ? OR email LIKE ? OR account_number LIKE ?)
                ORDER BY created_at DESC
                """;
        List<User> out = new ArrayList<>();
        String like = "%" + (query == null ? "" : query.trim()) + "%";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, query == null ? "" : query.trim());
            ps.setString(2, like);
            ps.setString(3, like);
            ps.setString(4, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        }
        return out;
    }

    public boolean existsEmailOrPhoneOrAccount(String email, String phone, String account) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE email = ? OR phone = ? OR account_number = ?";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, phone);
            ps.setString(3, account);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsEmailOrPhone(String email, String phone) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE email = ? OR phone = ?";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, phone);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsAccount(String account) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE account_number = ?";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, account);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void create(User user) throws SQLException {
        String sql = """
                INSERT INTO users(full_name,email,phone,password_hash,role,account_number,balance)
                VALUES(?,?,?,?,?,?,?)
                """;
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, user.getFullName());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getPhone());
            ps.setString(4, user.getPasswordHash());
            ps.setString(5, user.getRole().name());
            ps.setString(6, user.getAccountNumber());
            ps.setBigDecimal(7, user.getBalance());
            ps.executeUpdate();
        }
    }

    public void updateProfile(int id, String fullName, String phone) throws SQLException {
        String sql = "UPDATE users SET full_name = ?, phone = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, fullName);
            ps.setString(2, phone);
            ps.setInt(3, id);
            ps.executeUpdate();
        }
    }

    public void changePassword(int id, String hash) throws SQLException {
        String sql = "UPDATE users SET password_hash = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, hash);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void setBlocked(int id, boolean blocked) throws SQLException {
        String sql = "UPDATE users SET is_blocked = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?";
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBoolean(1, blocked);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void deleteCustomer(int id) throws SQLException {
        try (Connection c = DatabaseManager.connection(); PreparedStatement ps = c.prepareStatement("DELETE FROM users WHERE id = ? AND role = 'CUSTOMER'")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public BigDecimal balance(String account) throws SQLException {
        return findByAccount(account).map(User::getBalance).orElse(BigDecimal.ZERO);
    }

    private User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getInt("id"));
        u.setFullName(rs.getString("full_name"));
        u.setEmail(rs.getString("email"));
        u.setPhone(rs.getString("phone"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRole(User.Role.valueOf(rs.getString("role")));
        u.setAccountNumber(rs.getString("account_number"));
        u.setBalance(rs.getBigDecimal("balance") == null ? BigDecimal.ZERO : rs.getBigDecimal("balance"));
        u.setBlocked(rs.getBoolean("is_blocked"));
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp updated = rs.getTimestamp("updated_at");
        if (created != null) u.setCreatedAt(created.toLocalDateTime());
        if (updated != null) u.setUpdatedAt(updated.toLocalDateTime());
        return u;
    }
}
