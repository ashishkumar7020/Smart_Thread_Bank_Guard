package com.bankguard.service;

import com.bankguard.model.User;
import com.bankguard.repository.AuditLogRepository;
import com.bankguard.repository.UserRepository;
import com.bankguard.security.SecurityUtil;
import com.bankguard.security.SessionManager;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Optional;

public class AuthService {
    private final UserRepository users = new UserRepository();
    private final AuditLogRepository audit = new AuditLogRepository();

    public User login(String email, String password) throws SQLException {
        Optional<User> found = users.findByEmail(email == null ? "" : email.trim().toLowerCase());
        if (found.isEmpty() || !SecurityUtil.verify(password, found.get().getPasswordHash())) {
            audit.log(null, "FAILED_LOGIN email=" + email, "local-javafx");
            throw new IllegalArgumentException("Invalid email or password.");
        }
        User user = found.get();
        if (user.isBlocked()) throw new IllegalStateException("This account is blocked. Contact the administrator.");
        SessionManager.login(user);
        audit.log(user.getId(), "LOGIN role=" + user.getRole(), "local-javafx");
        return user;
    }

    public User register(String fullName, String email, String phone, String password) throws SQLException {
        if (fullName == null || fullName.trim().length() < 3) throw new IllegalArgumentException("Enter a valid full name.");
        if (!SecurityUtil.validEmail(email)) throw new IllegalArgumentException("Enter a valid email.");
        if (phone == null || !phone.matches("\\d{10,15}")) throw new IllegalArgumentException("Phone must be 10 to 15 digits.");
        if (!SecurityUtil.validPassword(password)) throw new IllegalArgumentException("Password needs 8+ chars, upper, lower, and number.");

        String normalizedEmail = email.trim().toLowerCase();
        String normalizedPhone = phone.trim();
        if (users.existsEmailOrPhone(normalizedEmail, normalizedPhone)) {
            throw new IllegalArgumentException("Email or phone already exists.");
        }

        String account;
        do {
            account = SecurityUtil.accountNumber();
        } while (users.existsAccount(account));

        User user = new User();
        user.setFullName(fullName.trim());
        user.setEmail(normalizedEmail);
        user.setPhone(normalizedPhone);
        user.setPasswordHash(SecurityUtil.hash(password));
        user.setRole(User.Role.CUSTOMER);
        user.setAccountNumber(account);
        user.setBalance(new BigDecimal("100000.00"));
        users.create(user);
        audit.log(null, "REGISTER email=" + user.getEmail() + " account=" + account, "local-javafx");
        return users.findByEmail(user.getEmail()).orElse(user);
    }

    public void logout() {
        User current = SessionManager.currentUser();
        audit.log(current == null ? null : current.getId(), "LOGOUT", "local-javafx");
        SessionManager.logout();
    }
}
