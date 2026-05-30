package com.bankguard.security;

import org.mindrot.jbcrypt.BCrypt;

import java.security.SecureRandom;
import java.util.regex.Pattern;

public final class SecurityUtil {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$");

    private SecurityUtil() {}

    public static String hash(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt(12));
    }

    public static boolean verify(String password, String hash) {
        return password != null && hash != null && BCrypt.checkpw(password, hash);
    }

    public static boolean validEmail(String email) {
        return email != null && EMAIL.matcher(email.trim()).matches();
    }

    public static boolean validPassword(String password) {
        return password != null && password.length() >= 8
                && password.matches(".*[A-Z].*")
                && password.matches(".*[a-z].*")
                && password.matches(".*\\d.*");
    }

    public static String accountNumber() {
        return "ACC" + (1000000000L + Math.abs(RANDOM.nextLong() % 8999999999L));
    }
}
