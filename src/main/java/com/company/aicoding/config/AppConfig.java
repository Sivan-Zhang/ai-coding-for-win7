package com.company.aicoding.config;

import com.company.aicoding.database.DemoDatabaseInitializer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

public class AppConfig {
    public static final String DEFAULT_MODEL_GATEWAY = "http://20.14.3.210:8089/gateway/chat/v1";
    private boolean autoApproveAgentActions;
    public boolean isAutoApproveAgentActions(){return autoApproveAgentActions;}
    public AppConfig withAutoApproveAgentActions(boolean value){AppConfig copy=withThinking(isThinkingEnabled(),thinkingParameterFormat,thinkingCustomTemplate);copy.autoApproveAgentActions=value;return copy;}
    private String databaseRole = "NORMAL";
    private String databaseRemark = "";
    private static final int DEFAULT_MAX_TOKENS = 8192;
    public static final String DEFAULT_DIGITAL_DONGAN_TEMPLATE_SVN_URL =
            "http://20.14.2.161:8091/svn/DigitalDa_PT/发布区/front-demo";
    // A typo such as 819200 can make a vLLM request exceed the server context window.
    private static final int MAX_REASONABLE_MAX_TOKENS = 65536;
    public static final File DEFAULT_FILE = new File(
            new File(System.getProperty("user.home"), ".ai-coding-client"),
            "config.properties");

    private final String apiBaseUrl;
    private final String apiKey;
    private final String model;
    private final int timeoutSeconds;
    private final double temperature;
    private final int maxTokens;
    private final boolean disableQwenThinking;
    private String thinkingParameterFormat = "qwen";
    private String thinkingCustomTemplate = com.company.aicoding.ai.ThinkingOptions.DEFAULT_TEMPLATE;
    private static final int DEFAULT_CONTEXT_TOKENS = 409600;
    private int contextWindowTokens = DEFAULT_CONTEXT_TOKENS;
    private int modelWindowTokens = DEFAULT_CONTEXT_TOKENS;
    private boolean autoDetectModelWindow = true;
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
    private final String digitalDonganTemplateSvnUrl;
    private final String svnClientExecutablePath;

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
                databaseMaxRows, databaseQueryTimeoutSeconds, 24, 30000);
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
        this(apiBaseUrl, apiKey, model, timeoutSeconds, temperature, maxTokens, disableQwenThinking,
                maxFileBytes, maxTotalBytes, databaseEnabled, databaseDriverClass, databaseDriverJar,
                databaseJdbcUrl, databaseUsername, databasePassword, databaseSchema, databaseMaxRows,
                databaseQueryTimeoutSeconds, agentMaxTurns, maxContextChars, codingConventionDocumentPath,
                uiScalePercent, databaseType, DEFAULT_DIGITAL_DONGAN_TEMPLATE_SVN_URL);
    }

    public AppConfig(String apiBaseUrl, String apiKey, String model, int timeoutSeconds,
                     double temperature, int maxTokens, boolean disableQwenThinking,
                     long maxFileBytes, long maxTotalBytes, boolean databaseEnabled,
                     String databaseDriverClass, String databaseDriverJar, String databaseJdbcUrl,
                     String databaseUsername, String databasePassword, String databaseSchema,
                     int databaseMaxRows, int databaseQueryTimeoutSeconds,
                     int agentMaxTurns, int maxContextChars, String codingConventionDocumentPath,
                     int uiScalePercent, String databaseType, String digitalDonganTemplateSvnUrl) {
        this(apiBaseUrl, apiKey, model, timeoutSeconds, temperature, maxTokens, disableQwenThinking,
                maxFileBytes, maxTotalBytes, databaseEnabled, databaseDriverClass, databaseDriverJar,
                databaseJdbcUrl, databaseUsername, databasePassword, databaseSchema, databaseMaxRows,
                databaseQueryTimeoutSeconds, agentMaxTurns, maxContextChars, codingConventionDocumentPath,
                uiScalePercent, databaseType, digitalDonganTemplateSvnUrl, "");
    }

    public AppConfig(String apiBaseUrl, String apiKey, String model, int timeoutSeconds,
                     double temperature, int maxTokens, boolean disableQwenThinking,
                     long maxFileBytes, long maxTotalBytes, boolean databaseEnabled,
                     String databaseDriverClass, String databaseDriverJar, String databaseJdbcUrl,
                     String databaseUsername, String databasePassword, String databaseSchema,
                     int databaseMaxRows, int databaseQueryTimeoutSeconds,
                     int agentMaxTurns, int maxContextChars, String codingConventionDocumentPath,
                     int uiScalePercent, String databaseType, String digitalDonganTemplateSvnUrl,
                     String svnClientExecutablePath) {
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
        this.agentMaxTurns = agentMaxTurns <= 0 ? 24 : agentMaxTurns;
        this.maxContextChars = maxContextChars <= 0 ? 30000 : maxContextChars;
        this.codingConventionDocumentPath = safeTrim(codingConventionDocumentPath);
        this.uiScalePercent = normalizeUiScalePercent(uiScalePercent);
        this.digitalDonganTemplateSvnUrl = safeTrim(digitalDonganTemplateSvnUrl).length() == 0
                ? DEFAULT_DIGITAL_DONGAN_TEMPLATE_SVN_URL : safeTrim(digitalDonganTemplateSvnUrl);
        this.svnClientExecutablePath = safeTrim(svnClientExecutablePath);
    }

    private static String migrateInternalUrl(String value){String url=value.trim().replaceAll("/+$","");return (url.equals("http://20.14.3.131")||url.equals("http://20.14.3.131/v1"))?"http://20.14.3.131:12000/v1":value;}

    public static AppConfig load() {
        // The single-file launcher runs from a temporary directory. Keep user settings outside it.
        if (!DEFAULT_FILE.isFile()) {
            File legacyFile = new File("config.properties");
            if (legacyFile.isFile()) {
                return load(legacyFile, true);
            }
        }
        return load(DEFAULT_FILE, true);
    }

    public static AppConfig load(File file) {
        return load(file, false);
    }

    static AppConfig load(File file, boolean migrateModelDefaults) {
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

        if (migrateModelDefaults && !"gateway-qwen38".equals(properties.getProperty("migration.modelDefaults"))) {
            applyDefaultModelProperties(properties);
            properties.setProperty("migration.modelDefaults", "gateway-qwen38");
            try {
                saveMigratedProperties(file, properties);
            } catch (java.io.IOException ex) {
                java.util.logging.Logger.getLogger(AppConfig.class.getName()).warning("无法保存默认模型配置迁移，下次启动将重试。");
            }
        }

        return fromProperties(properties);
    }

    static AppConfig fromProperties(Properties properties) {
        String databaseDriverClass = properties.getProperty("db.driverClass", "");
        String databaseJdbcUrl = properties.getProperty("db.jdbcUrl", "");
        String databaseUsername = properties.getProperty("db.username", "");
        String databasePassword = properties.getProperty("db.password", "");
        if (properties.containsKey("db.passwordProtected")) {
            try {
                databasePassword = com.company.aicoding.account.RememberedCredential.unprotectText(
                        properties.getProperty("db.passwordProtected"));
            } catch (java.io.IOException | IllegalArgumentException ex) {
                databasePassword = "";
            }
        }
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

        AppConfig loaded = new AppConfig(
                migrateInternalUrl(properties.getProperty("api.baseUrl", DEFAULT_MODEL_GATEWAY)),
                properties.getProperty("api.key", ""),
                properties.getProperty("api.model", "Qwen3.8-27B"),
                parseInt(properties.getProperty("api.timeoutSeconds"), 60),
                parseDouble(properties.getProperty("api.temperature"), 0.2d),
                parseInt(properties.getProperty("api.maxTokens"), DEFAULT_MAX_TOKENS),
                !parseBoolean(properties.getProperty("api.thinkingEnabled"),
                        !parseBoolean(properties.getProperty("api.disableQwenThinking"), true)),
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
                parseInt(properties.getProperty("agent.maxTurns"), 24),
                parseInt(properties.getProperty("limits.maxContextChars"), 30000),
                properties.getProperty("coding.conventionDocumentPath", ""),
                parseInt(properties.getProperty("ui.scalePercent"), 0),
                properties.getProperty("db.type", ""),
                properties.getProperty("project.digitalDonganTemplateSvnUrl", DEFAULT_DIGITAL_DONGAN_TEMPLATE_SVN_URL),
                properties.getProperty("project.svnClientExecutablePath", "")
        );
        loaded.thinkingParameterFormat = properties.getProperty("api.thinkingParameterFormat", "qwen");
        loaded.thinkingCustomTemplate = properties.getProperty("api.thinkingCustomTemplate",
                com.company.aicoding.ai.ThinkingOptions.DEFAULT_TEMPLATE);
        loaded.contextWindowTokens = normalizeContextTokens(parseInt(properties.getProperty("limits.contextWindowTokens"), DEFAULT_CONTEXT_TOKENS));
        loaded.modelWindowTokens = normalizeContextTokens(parseInt(properties.getProperty("api.modelWindowTokens"), DEFAULT_CONTEXT_TOKENS));
        loaded.autoDetectModelWindow = parseBoolean(properties.getProperty("api.autoDetectModelWindow"), true);
        loaded.databaseRemark = safeTrim(properties.getProperty("db.remark", ""));
        loaded.databaseRole = normalizeDatabaseRole(properties.getProperty("db.role", "NORMAL"));
        loaded.autoApproveAgentActions = parseBoolean(properties.getProperty("agent.autoApproveActions"),false);
        return loaded;
    }

    private static void applyDefaultModelProperties(Properties properties) {
        properties.setProperty("api.baseUrl", DEFAULT_MODEL_GATEWAY);
        properties.setProperty("api.key", "");
        properties.setProperty("api.model", "Qwen3.8-27B");
        properties.setProperty("api.timeoutSeconds", "60");
        properties.setProperty("api.temperature", "0.2");
        properties.setProperty("api.maxTokens", Integer.toString(DEFAULT_MAX_TOKENS));
        properties.setProperty("api.thinkingEnabled", "false");
        properties.setProperty("api.disableQwenThinking", "true");
        properties.setProperty("api.thinkingParameterFormat", "qwen");
        properties.remove("api.thinkingCustomTemplate");
        properties.setProperty("limits.contextWindowTokens", Integer.toString(DEFAULT_CONTEXT_TOKENS));
        properties.setProperty("api.modelWindowTokens", Integer.toString(DEFAULT_CONTEXT_TOKENS));
        properties.setProperty("api.autoDetectModelWindow", "true");
    }

    private static void saveMigratedProperties(File file, Properties properties) throws java.io.IOException {
        java.nio.file.Path destination = file.toPath().toAbsolutePath();
        java.nio.file.Files.createDirectories(destination.getParent());
        java.nio.file.Path temp = java.nio.file.Files.createTempFile(destination.getParent(), ".config-", ".tmp");
        try {
            try (OutputStream output = java.nio.file.Files.newOutputStream(temp)) {
                properties.store(output, "Dongyao Lingxi configuration");
            }
            try {
                java.nio.file.Files.move(temp, destination, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                java.nio.file.Files.move(temp, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            java.nio.file.Files.deleteIfExists(temp);
        }
    }

    private static int normalizeMaxTokens(int value) {
        if (value <= 0 || value > MAX_REASONABLE_MAX_TOKENS) {
            return DEFAULT_MAX_TOKENS;
        }
        return value;
    }

    private static int normalizeUiScalePercent(int value) {
        return value == 100 || value == 125 || value == 150 || value == 175 || value == 200 ? value : 0;
    }

    void writeDatabaseProperties(Properties properties) throws java.io.IOException {
        properties.setProperty("db.enabled", String.valueOf(databaseEnabled));
        properties.setProperty("db.type", databaseType);
        properties.setProperty("db.driverClass", databaseDriverClass);
        properties.setProperty("db.driverJar", databaseDriverJar);
        properties.setProperty("db.jdbcUrl", databaseJdbcUrl);
        properties.setProperty("db.username", databaseUsername);
        if (!databasePassword.isEmpty()) {
            properties.setProperty("db.passwordProtected",
                    com.company.aicoding.account.RememberedCredential.protectText(databasePassword));
        }
        properties.setProperty("db.role", databaseRole);
        properties.setProperty("db.remark", databaseRemark);
        properties.setProperty("db.schema", databaseSchema);
        properties.setProperty("db.maxRows", String.valueOf(databaseMaxRows));
        properties.setProperty("db.queryTimeoutSeconds", String.valueOf(databaseQueryTimeoutSeconds));
    }

    public void save() throws java.io.IOException {
        save(DEFAULT_FILE);
    }

    public void save(File file) throws java.io.IOException {
        Properties properties = new Properties();
        if (DEFAULT_FILE.equals(file)) properties.setProperty("migration.modelDefaults", "gateway-qwen38");
        properties.setProperty("api.baseUrl", apiBaseUrl);
        properties.setProperty("agent.autoApproveActions",String.valueOf(autoApproveAgentActions));
        properties.setProperty("api.key", apiKey);
        properties.setProperty("api.model", model);
        properties.setProperty("api.timeoutSeconds", String.valueOf(timeoutSeconds));
        properties.setProperty("api.temperature", String.valueOf(temperature));
        properties.setProperty("api.maxTokens", String.valueOf(maxTokens));
        properties.setProperty("api.disableQwenThinking", String.valueOf(disableQwenThinking));
        properties.setProperty("api.thinkingEnabled", String.valueOf(isThinkingEnabled()));
        properties.setProperty("api.thinkingParameterFormat", thinkingParameterFormat);
        properties.setProperty("api.thinkingCustomTemplate", thinkingCustomTemplate);
        properties.setProperty("limits.contextWindowTokens", String.valueOf(contextWindowTokens));
        properties.setProperty("api.modelWindowTokens", String.valueOf(modelWindowTokens));
        properties.setProperty("api.autoDetectModelWindow", String.valueOf(autoDetectModelWindow));
        properties.setProperty("limits.maxFileBytes", String.valueOf(maxFileBytes));
        properties.setProperty("limits.maxTotalBytes", String.valueOf(maxTotalBytes));
        writeDatabaseProperties(properties);
        properties.setProperty("agent.maxTurns", String.valueOf(agentMaxTurns));
        properties.setProperty("limits.maxContextChars", String.valueOf(maxContextChars));
        properties.setProperty("coding.conventionDocumentPath", codingConventionDocumentPath);
        properties.setProperty("ui.scalePercent", String.valueOf(uiScalePercent));
        properties.setProperty("project.digitalDonganTemplateSvnUrl", digitalDonganTemplateSvnUrl);
        properties.setProperty("project.svnClientExecutablePath", svnClientExecutablePath);

        OutputStream outputStream = null;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                throw new java.io.IOException("Cannot create config directory: " + parent);
            }
            outputStream = new FileOutputStream(file);
            properties.store(outputStream, "Dongyao Lingxi configuration");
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
        String result = value == null ? "" : value.trim();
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
        return (int) Math.max(maxContextChars, Math.min(4000000L, (long) contextWindowTokens * 4));
    }

    public String getCodingConventionDocumentPath() {
        return codingConventionDocumentPath;
    }

    /** 0 means automatic; other values are a user-selected percent applied at the next launch. */
    public int getUiScalePercent() {
        return uiScalePercent;
    }

    public String getDigitalDonganTemplateSvnUrl() {
        return digitalDonganTemplateSvnUrl;
    }

    public String getSvnClientExecutablePath() {
        return svnClientExecutablePath;
    }

    /** Keeps a changed template address for the next project creation as well. */
    public AppConfig withDigitalDonganTemplateSvnUrl(String templateSvnUrl) {
        return new AppConfig(apiBaseUrl, apiKey, model, timeoutSeconds, temperature, maxTokens,
                disableQwenThinking, maxFileBytes, maxTotalBytes, databaseEnabled, databaseDriverClass,
                databaseDriverJar, databaseJdbcUrl, databaseUsername, databasePassword, databaseSchema,
                databaseMaxRows, databaseQueryTimeoutSeconds, agentMaxTurns, maxContextChars,
                codingConventionDocumentPath, uiScalePercent, databaseType, templateSvnUrl,
                svnClientExecutablePath).withThinking(isThinkingEnabled(), thinkingParameterFormat, thinkingCustomTemplate)
                .withContextBudget(contextWindowTokens, modelWindowTokens, autoDetectModelWindow).withDatabaseRole(databaseRole).withDatabaseRemark(databaseRemark).withAutoApproveAgentActions(autoApproveAgentActions);
    }

    public boolean isThinkingEnabled() { return !disableQwenThinking; }
    public String getThinkingParameterFormat() { return thinkingParameterFormat; }
    public String getThinkingCustomTemplate() { return thinkingCustomTemplate; }

    public AppConfig withThinking(boolean enabled, String format, String template) {
        return copyWithConnection(apiBaseUrl, apiKey, model, enabled, format, template);
    }

    public AppConfig withModelConnection(String url, String key, String modelName) {
        return copyWithConnection(url, key, modelName, isThinkingEnabled(),
                thinkingParameterFormat, thinkingCustomTemplate);
    }

    private AppConfig copyWithConnection(String url, String key, String modelName,
                                         boolean enabled, String format, String template) {
        AppConfig copy = new AppConfig(url, key, modelName, timeoutSeconds, temperature, maxTokens,
                !enabled, maxFileBytes, maxTotalBytes, databaseEnabled, databaseDriverClass,
                databaseDriverJar, databaseJdbcUrl, databaseUsername, databasePassword, databaseSchema,
                databaseMaxRows, databaseQueryTimeoutSeconds, agentMaxTurns, maxContextChars,
                codingConventionDocumentPath, uiScalePercent, databaseType, digitalDonganTemplateSvnUrl,
                svnClientExecutablePath);
        copy.thinkingParameterFormat = format == null ? "qwen" : format;
        copy.thinkingCustomTemplate = template == null ? com.company.aicoding.ai.ThinkingOptions.DEFAULT_TEMPLATE : template;
        copy.contextWindowTokens = contextWindowTokens;
        copy.modelWindowTokens = modelWindowTokens;
        copy.autoDetectModelWindow = autoDetectModelWindow;
        copy.databaseRole = databaseRole;
        copy.databaseRemark = databaseRemark;
        copy.autoApproveAgentActions=autoApproveAgentActions;
        return copy;
    }

    public int getContextWindowTokens() { return contextWindowTokens; }
    public String getDatabaseRemark() { return databaseRemark; }

    public AppConfig withDatabaseRemark(String remark) {
        AppConfig copy = withThinking(isThinkingEnabled(), thinkingParameterFormat, thinkingCustomTemplate);
        copy.databaseRemark = safeTrim(remark);
        return copy;
    }

    public String getDatabaseRole() { return databaseRole; }
    private static String normalizeDatabaseRole(String role) {
        String value=role==null?"NORMAL":role.trim().toUpperCase(java.util.Locale.ROOT);
        return "SYSDBA".equals(value)||"SYSOPER".equals(value)?value:"NORMAL";
    }
    public AppConfig withDatabaseRole(String role) {
        String value=normalizeDatabaseRole(role);
        if(role!=null&&!value.equals(role.trim().toUpperCase(java.util.Locale.ROOT)))throw new IllegalArgumentException("不支持的数据库角色："+role);
        AppConfig copy=withThinking(isThinkingEnabled(),thinkingParameterFormat,thinkingCustomTemplate);copy.databaseRole=value;return copy;
    }
    public int getModelWindowTokens() { return modelWindowTokens; }
    public boolean isAutoDetectModelWindow() { return autoDetectModelWindow; }
    private static int normalizeContextTokens(int value) { return value >= 1024 && value <= 4000000 ? value : DEFAULT_CONTEXT_TOKENS; }
    public AppConfig withContextBudget(int totalTokens, int modelTokens, boolean autoDetect) {
        if (totalTokens < 1024 || totalTokens > 4000000 || modelTokens < 1024 || modelTokens > 4000000)
            throw new IllegalArgumentException("上下文 Token 必须在 1024 到 4000000 之间。");
        AppConfig copy = withThinking(isThinkingEnabled(), thinkingParameterFormat, thinkingCustomTemplate);
        copy.contextWindowTokens = totalTokens;
        copy.modelWindowTokens = modelTokens;
        copy.autoDetectModelWindow = autoDetect;
        return copy;
    }
}
