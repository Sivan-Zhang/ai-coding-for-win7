package com.company.aicoding.config;

import com.company.aicoding.database.DemoDatabaseInitializer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

public class AppConfig {
    private static final int DEFAULT_MAX_TOKENS = 8192;
    // A typo such as 819200 can make a vLLM request exceed the server context window.
    private static final int MAX_REASONABLE_MAX_TOKENS = 65536;
    public static final File DEFAULT_FILE = new File(
            new File(System.getProperty("user.home"), ".ai-coding-for-win7"),
            "config.properties");

    private final String apiBaseUrl;
    private final String apiKey;
    private final String model;
    private final int timeoutSeconds;
    private final double temperature;
    private final int maxTokens;
    private final boolean disableQwenThinking;
    private final long maxFileBytes;
    private final long maxTotalBytes;
    private final boolean databaseEnabled;
    private final String databaseType;
    private final String databaseDriverClass;
    private final String databaseDriverJar;
    private final String databaseJdbcUrl;
    private final String databaseUsername;
    private final String databasePassword;
    private final String databaseSchema;
    private final int databaseMaxRows;
    private final int databaseQueryTimeoutSeconds;
    private final int agentMaxTurns;
    private final int maxContextChars;
    private final String codingConventionDocumentPath;
    private final int uiScalePercent;

    public AppConfig(String apiBaseUrl, String apiKey, String model, int timeoutSeconds,
                     double temperature, int maxTokens, boolean disableQwenThinking,
                     long maxFileBytes, long maxTotalBytes) {
        this(apiBaseUrl, apiKey, model, timeoutSeconds, temperature, maxTokens, disableQwenThinking,
                maxFileBytes, maxTotalBytes, false, "", "", "", "", "", "", 200, 30);
    }

    public AppConfig(String apiBaseUrl, String apiKey, String model, int timeoutSeconds,
                     double temperature, int maxTokens, boolean disableQwenThinking,
                     long maxFileBytes, long maxTotalBytes, boolean databaseEnabled,
                     String databaseDriverClass, String databaseDriverJar, String databaseJdbcUrl,
                     String databaseUsername, String databasePassword, String databaseSchema,
                     int databaseMaxRows, int databaseQueryTimeoutSeconds) {
        this(apiBaseUrl, apiKey, model, timeoutSeconds, temperature, maxTokens, disableQwenThinking,
                maxFileBytes, maxTotalBytes, databaseEnabled, databaseDriverClass, databaseDriverJar,
                databaseJdbcUrl, databaseUsername, databasePassword, databaseSchema,
                databaseMaxRows, databaseQueryTimeoutSeconds, 6, 30000);
    }

    public AppConfig(String apiBaseUrl, String apiKey, String model, int timeoutSeconds,
                     double temperature, int maxTokens, boolean disableQwenThinking,
                     long maxFileBytes, long maxTotalBytes, boolean databaseEnabled,
                     String databaseDriverClass, String databaseDriverJar, String databaseJdbcUrl,
                     String databaseUsername, String databasePassword, String databaseSchema,
                     int databaseMaxRows, int databaseQueryTimeoutSeconds,
                     int agentMaxTurns, int maxContextChars) {
        this(apiBaseUrl, apiKey, model, timeoutSeconds, temperature, maxTokens, disableQwenThinking,
                maxFileBytes, maxTotalBytes, databaseEnabled, databaseDriverClass, databaseDriverJar,
                databaseJdbcUrl, databaseUsername, databasePassword, databaseSchema,
                databaseMaxRows, databaseQueryTimeoutSeconds, agentMaxTurns, maxContextChars, "");
    }

    public AppConfig(String apiBaseUrl, String apiKey, String model, int timeoutSeconds,
                     double temperature, int maxTokens, boolean disableQwenThinking,
                     long maxFileBytes, long maxTotalBytes, boolean databaseEnabled,
                     String databaseDriverClass, String databaseDriverJar, String databaseJdbcUrl,
                     String databaseUsername, String databasePassword, String databaseSchema,
                     int databaseMaxRows, int databaseQueryTimeoutSeconds,
                     int agentMaxTurns, int maxContextChars, String codingConventionDocumentPath) {
        this(apiBaseUrl, apiKey, model, timeoutSeconds, temperature, maxTokens, disableQwenThinking,
                maxFileBytes, maxTotalBytes, databaseEnabled, databaseDriverClass, databaseDriverJar,
                databaseJdbcUrl, databaseUsername, databasePassword, databaseSchema, databaseMaxRows,
                databaseQueryTimeoutSeconds, agentMaxTurns, maxContextChars, codingConventionDocumentPath, 0);
    }

    public AppConfig(String apiBaseUrl, String apiKey, String model, int timeoutSeconds,
                     double temperature, int maxTokens, boolean disableQwenThinking,
                     long maxFileBytes, long maxTotalBytes, boolean databaseEnabled,
                     String databaseDriverClass, String databaseDriverJar, String databaseJdbcUrl,
                     String databaseUsername, String databasePassword, String databaseSchema,
                     int databaseMaxRows, int databaseQueryTimeoutSeconds,
                     int agentMaxTurns, int maxContextChars, String codingConventionDocumentPath,
                     int uiScalePercent) {
        this(apiBaseUrl, apiKey, model, timeoutSeconds, temperature, maxTokens, disableQwenThinking,
                maxFileBytes, maxTotalBytes, databaseEnabled, databaseDriverClass, databaseDriverJar,
                databaseJdbcUrl, databaseUsername, databasePassword, databaseSchema, databaseMaxRows,
                databaseQueryTimeoutSeconds, agentMaxTurns, maxContextChars, codingConventionDocumentPath,
                uiScalePercent, "");
    }

    public AppConfig(String apiBaseUrl, String apiKey, String model, int timeoutSeconds,
                     double temperature, int maxTokens, boolean disableQwenThinking,
                     long maxFileBytes, long maxTotalBytes, boolean databaseEnabled,
                     String databaseDriverClass, String databaseDriverJar, String databaseJdbcUrl,
                     String databaseUsername, String databasePassword, String databaseSchema,
                     int databaseMaxRows, int databaseQueryTimeoutSeconds,
                     int agentMaxTurns, int maxContextChars, String codingConventionDocumentPath,
                     int uiScalePercent, String databaseType) {
        this.apiBaseUrl = trimTrailingSlash(apiBaseUrl);
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null ? "" : model.trim();
        this.timeoutSeconds = timeoutSeconds;
        this.temperature = temperature;
        this.maxTokens = normalizeMaxTokens(maxTokens);
        this.disableQwenThinking = disableQwenThinking;
        this.maxFileBytes = maxFileBytes;
        this.maxTotalBytes = maxTotalBytes;
        this.databaseEnabled = databaseEnabled;
        this.databaseType = safeTrim(databaseType);
        this.databaseDriverClass = safeTrim(databaseDriverClass);
        this.databaseDriverJar = safeTrim(databaseDriverJar);
        this.databaseJdbcUrl = safeTrim(databaseJdbcUrl);
        this.databaseUsername = safeTrim(databaseUsername);
        this.databasePassword = databasePassword == null ? "" : databasePassword;
        this.databaseSchema = safeTrim(databaseSchema);
        this.databaseMaxRows = databaseMaxRows <= 0 ? 200 : databaseMaxRows;
        this.databaseQueryTimeoutSeconds = databaseQueryTimeoutSeconds <= 0 ? 30 : databaseQueryTimeoutSeconds;
        this.agentMaxTurns = agentMaxTurns <= 0 ? 6 : agentMaxTurns;
        this.maxContextChars = maxContextChars <= 0 ? 30000 : maxContextChars;
        this.codingConventionDocumentPath = safeTrim(codingConventionDocumentPath);
        this.uiScalePercent = normalizeUiScalePercent(uiScalePercent);
    }

    public static AppConfig load() {
        // The single-file launcher runs from a temporary directory. Keep user settings outside it.
        if (!DEFAULT_FILE.isFile()) {
            File legacyFile = new File("config.properties");
            if (legacyFile.isFile()) {
                return load(legacyFile);
            }
        }
        return load(DEFAULT_FILE);
    }

    public static AppConfig load(File file) {
        Properties properties = new Properties();
        if (file.isFile()) {
            InputStream inputStream = null;
            try {
                inputStream = new FileInputStream(file);
                properties.load(inputStream);
            } catch (Exception ignored) {
                // Defaults below keep the app launchable even if config is temporarily invalid.
            } finally {
                if (inputStream != null) {
                    try {
                        inputStream.close();
                    } catch (Exception ignored) {
                    }
                }
            }
        }

        String databaseDriverClass = properties.getProperty("db.driverClass", "");
        String databaseJdbcUrl = properties.getProperty("db.jdbcUrl", "");
        String databaseUsername = properties.getProperty("db.username", "");
        String databasePassword = properties.getProperty("db.password", "");
        String databaseSchema = properties.getProperty("db.schema", "");
        // Migrate the legacy bundled leave-db demo. It was created with a different account in
        // some early builds, which made the later "readonly_user" preset permanently fail.
        if ("org.h2.Driver".equals(databaseDriverClass)
                && databaseJdbcUrl.startsWith("jdbc:h2:file:./demo-database/leave-db;")) {
            databaseJdbcUrl = DemoDatabaseInitializer.DEFAULT_JDBC_URL;
            databaseUsername = "sa";
            databasePassword = "";
            databaseSchema = "PUBLIC";
        }

        return new AppConfig(
                properties.getProperty("api.baseUrl", "http://127.0.0.1:8000/v1"),
                properties.getProperty("api.key", ""),
                properties.getProperty("api.model", "Qwen3-32B"),
                parseInt(properties.getProperty("api.timeoutSeconds"), 120),
                parseDouble(properties.getProperty("api.temperature"), 0.2d),
                parseInt(properties.getProperty("api.maxTokens"), DEFAULT_MAX_TOKENS),
                parseBoolean(properties.getProperty("api.disableQwenThinking"), true),
                parseLong(properties.getProperty("limits.maxFileBytes"), 200000L),
                parseLong(properties.getProperty("limits.maxTotalBytes"), 800000L),
                parseBoolean(properties.getProperty("db.enabled"), true),
                databaseDriverClass,
                properties.getProperty("db.driverJar", ""),
                databaseJdbcUrl,
                databaseUsername,
                databasePassword,
                databaseSchema,
                parseInt(properties.getProperty("db.maxRows"), 200),
                parseInt(properties.getProperty("db.queryTimeoutSeconds"), 30),
                parseInt(properties.getProperty("agent.maxTurns"), 6),
                parseInt(properties.getProperty("limits.maxContextChars"), 30000),
                properties.getProperty("coding.conventionDocumentPath", ""),
                parseInt(properties.getProperty("ui.scalePercent"), 0),
                properties.getProperty("db.type", "")
        );
    }

    private static int normalizeMaxTokens(int value) {
        if (value <= 0 || value > MAX_REASONABLE_MAX_TOKENS) {
            return DEFAULT_MAX_TOKENS;
        }
        return value;
    }

    private static int normalizeUiScalePercent(int value) {
        return value == 100 || value == 125 || value == 150 || value == 175 ? value : 0;
    }

    public void save() throws java.io.IOException {
        save(DEFAULT_FILE);
    }

    public void save(File file) throws java.io.IOException {
        Properties properties = new Properties();
        properties.setProperty("api.baseUrl", apiBaseUrl);
        properties.setProperty("api.key", apiKey);
        properties.setProperty("api.model", model);
        properties.setProperty("api.timeoutSeconds", String.valueOf(timeoutSeconds));
        properties.setProperty("api.temperature", String.valueOf(temperature));
        properties.setProperty("api.maxTokens", String.valueOf(maxTokens));
        properties.setProperty("api.disableQwenThinking", String.valueOf(disableQwenThinking));
        properties.setProperty("limits.maxFileBytes", String.valueOf(maxFileBytes));
        properties.setProperty("limits.maxTotalBytes", String.valueOf(maxTotalBytes));
        properties.setProperty("db.enabled", String.valueOf(databaseEnabled));
        properties.setProperty("db.type", databaseType);
        properties.setProperty("db.driverClass", databaseDriverClass);
        properties.setProperty("db.driverJar", databaseDriverJar);
        properties.setProperty("db.jdbcUrl", databaseJdbcUrl);
        properties.setProperty("db.username", databaseUsername);
        properties.setProperty("db.password", databasePassword);
        properties.setProperty("db.schema", databaseSchema);
        properties.setProperty("db.maxRows", String.valueOf(databaseMaxRows));
        properties.setProperty("db.queryTimeoutSeconds", String.valueOf(databaseQueryTimeoutSeconds));
        properties.setProperty("agent.maxTurns", String.valueOf(agentMaxTurns));
        properties.setProperty("limits.maxContextChars", String.valueOf(maxContextChars));
        properties.setProperty("coding.conventionDocumentPath", codingConventionDocumentPath);
        properties.setProperty("ui.scalePercent", String.valueOf(uiScalePercent));

        OutputStream outputStream = null;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                throw new java.io.IOException("Cannot create config directory: " + parent);
            }
            outputStream = new FileOutputStream(file);
            properties.store(outputStream, "AI Coding for Win7 configuration");
        } finally {
            if (outputStream != null) {
                outputStream.close();
            }
        }
    }

    private static int parseInt(String value, int defaultValue) {
        try {
            return Integer.parseInt(value);
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private static double parseDouble(String value, double defaultValue) {
        try {
            return Double.parseDouble(value);
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private static long parseLong(String value, long defaultValue) {
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private static boolean parseBoolean(String value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        return Boolean.parseBoolean(value.trim());
    }

    private static String trimTrailingSlash(String value) {
        String result = value == null || value.trim().isEmpty() ? "http://127.0.0.1:8000/v1" : value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private static String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }

    public String getApiBaseUrl() {
        return apiBaseUrl;
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getModel() {
        return model;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public double getTemperature() {
        return temperature;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public boolean isDisableQwenThinking() {
        return disableQwenThinking;
    }

    public long getMaxFileBytes() {
        return maxFileBytes;
    }

    public long getMaxTotalBytes() {
        return maxTotalBytes;
    }

    public boolean isDatabaseEnabled() {
        return databaseEnabled;
    }

    public String getDatabaseType() {
        return databaseType;
    }

    public String getDatabaseDriverClass() {
        return databaseDriverClass;
    }

    public String getDatabaseDriverJar() {
        return databaseDriverJar;
    }

    public String getDatabaseJdbcUrl() {
        return databaseJdbcUrl;
    }

    public String getDatabaseUsername() {
        return databaseUsername;
    }

    public String getDatabasePassword() {
        return databasePassword;
    }

    public String getDatabaseSchema() {
        return databaseSchema;
    }

    public int getDatabaseMaxRows() {
        return databaseMaxRows;
    }

    public int getDatabaseQueryTimeoutSeconds() {
        return databaseQueryTimeoutSeconds;
    }

    public int getAgentMaxTurns() {
        return agentMaxTurns;
    }

    public int getMaxContextChars() {
        return maxContextChars;
    }

    public String getCodingConventionDocumentPath() {
        return codingConventionDocumentPath;
    }

    /** 0 means automatic; other values are a user-selected percent applied at the next launch. */
    public int getUiScalePercent() {
        return uiScalePercent;
    }
}
