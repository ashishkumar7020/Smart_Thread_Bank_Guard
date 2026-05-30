package com.bankguard.security;

import com.bankguard.model.User;

public final class SessionManager {
    private static User currentUser;

    private SessionManager() {}

    public static void login(User user) {
        currentUser = user;
    }

    public static User currentUser() {
        return currentUser;
    }

    public static boolean isAdmin() {
        return currentUser != null && currentUser.getRole() == User.Role.ADMIN;
    }

    public static void logout() {
        currentUser = null;
    }
}
