package com.bankguard.service;

import com.bankguard.repository.AuditLogRepository;
import com.bankguard.repository.FraudAlertRepository;
import com.bankguard.repository.UserRepository;

import java.sql.SQLException;

public class AdminService {
    private final UserRepository users = new UserRepository();
    private final AuditLogRepository audit = new AuditLogRepository();
    private final FraudAlertRepository alerts = new FraudAlertRepository();

    public UserRepository users() { return users; }
    public AuditLogRepository audit() { return audit; }
    public FraudAlertRepository alerts() { return alerts; }

    public void blockUser(int id, boolean blocked) throws SQLException {
        users.setBlocked(id, blocked);
        audit.log(null, (blocked ? "BLOCK_USER " : "UNBLOCK_USER ") + id, "local-javafx");
    }

    public void deleteUser(int id) throws SQLException {
        users.deleteCustomer(id);
        audit.log(null, "DELETE_USER " + id, "local-javafx");
    }
}
