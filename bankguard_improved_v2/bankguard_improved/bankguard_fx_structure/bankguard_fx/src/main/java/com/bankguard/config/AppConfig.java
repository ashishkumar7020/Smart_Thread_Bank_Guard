package com.bankguard.config;

public final class AppConfig {
    private static final java.util.Properties FILE_PROPS = loadFileProps();

    private AppConfig() {}

    public static String env(String key, String fallback) {
        String value = System.getenv(key);
        if (value != null && !value.isBlank()) return value;
        String fileValue = FILE_PROPS.getProperty(key);
        return fileValue == null || fileValue.isBlank() ? fallback : fileValue;
    }

    public static String dbUrl() {
        String explicit = env("BANKGUARD_DB_URL", "");
        if (!explicit.isBlank()) return explicit;
        String host = env("BANKGUARD_DB_HOST", "localhost");
        String port = env("BANKGUARD_DB_PORT", "3306");
        String name = env("BANKGUARD_DB_NAME", "bankguard_ai_db");
        return "jdbc:mysql://%s:%s/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC".formatted(host, port, name);
    }

    public static String dbUser() {
        return env("BANKGUARD_DB_USER", "root");
    }

    public static String dbPassword() {
        return env("BANKGUARD_DB_PASSWORD", env("BANKGUARD_DB_PASS", ""));
    }

    public static String aiProvider() {
        return env("BANKGUARD_AI_PROVIDER", "GEMINI").trim().toUpperCase();
    }

    public static String openAiKey() {
        return cleanKey(env("OPENAI_API_KEY", ""));
    }

    public static String openAiModel() {
        return env("OPENAI_MODEL", "gpt-4.1-mini");
    }

    public static String geminiKey() {
        return cleanKey(env("GEMINI_API_KEY", ""));
    }

    public static String geminiModel() {
        String model = env("GEMINI_MODEL", "gemini-2.0-flash-lite").trim();
        return model.startsWith("models/") ? model.substring("models/".length()) : model;
    }

    public static String groqKey() {
        return cleanKey(env("GROQ_API_KEY", ""));
    }

    public static String groqModel() {
        return env("GROQ_MODEL", "llama-3.1-8b-instant").trim();
    }

    public static boolean aiDebug() {
        return Boolean.parseBoolean(env("BANKGUARD_AI_DEBUG", "true"));
    }

    public static boolean aiConfigured() {
        return switch (aiProvider()) {
            case "GEMINI" -> !geminiKey().isBlank();
            case "GROQ" -> !groqKey().isBlank();
            default -> !openAiKey().isBlank();
        };
    }

    public static String missingAiMessage() {
        if (aiProvider().equals("GEMINI")) {
            return "Gemini API key is missing or still has a placeholder value. Add a real GEMINI_API_KEY in db.properties, then restart the app.";
        }
        if (aiProvider().equals("GROQ")) {
            return "Groq API key is missing or still has a placeholder value. Add a real GROQ_API_KEY in db.properties, then restart the app.";
        }
        return "OpenAI API key is missing or still has a placeholder value. Add a real OPENAI_API_KEY in db.properties, then restart the app.";
    }

    private static String cleanKey(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        String lower = trimmed.toLowerCase();
        if (trimmed.isBlank()
                || lower.contains("your-")
                || lower.contains("replace-me")
                || lower.equals("api-key")) {
            return "";
        }
        return trimmed;
    }

    private static java.util.Properties loadFileProps() {
        java.util.Properties props = new java.util.Properties();
        java.nio.file.Path path = java.nio.file.Path.of("db.properties");
        if (java.nio.file.Files.exists(path)) {
            try (java.io.Reader reader = java.nio.file.Files.newBufferedReader(path)) {
                props.load(reader);
            } catch (java.io.IOException ignored) {
            }
        }
        return props;
    }
}
