package com.company.aicoding.log;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.Date;

public class AuditLogger {
    private static final int MAX_MESSAGE_LENGTH = 1200;
    private static final File DEFAULT_LOG_DIR = new File(
            new File(System.getProperty("user.home"), ".ai-coding-client"), "logs");
    private static final AuditLogger DEFAULT = new AuditLogger(new File(DEFAULT_LOG_DIR, "audit.log"));

    private final File logFile;

    public AuditLogger(File logFile) {
        this.logFile = logFile;
    }

    public static AuditLogger getDefault() {
        return DEFAULT;
    }

    public File getLogFile() {
        return logFile;
    }

    public static File getDefaultLogDirectory() {
        return DEFAULT_LOG_DIR;
    }

    public synchronized void log(String event, String message) {
        // Only an allowlisted event name reaches telemetry, never this diagnostic message.
        com.company.aicoding.account.UsageTracker.audit(event);
        try {
            File parent = logFile.getParentFile();
            if (parent != null && !parent.isDirectory()) {
                parent.mkdirs();
            }
            String line = timestamp() + " [" + sanitize(event) + "] " + sanitize(message) + System.lineSeparator();
            Files.write(logFile.toPath(), line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // Logging must never break the coding workflow.
        }
    }

    private String timestamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
    }

    private String sanitize(String value) {
        String result = value == null ? "" : value;
        result = result.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ');
        result = result.replaceAll("\\s+", " ").trim();
        result = result.replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ***");
        result = result.replaceAll("(?i)(api[_-]?key\\s*[=:]\\s*)[^\\s,;]+", "$1***");
        if (result.length() > MAX_MESSAGE_LENGTH) {
            result = result.substring(0, MAX_MESSAGE_LENGTH) + "...";
        }
        return result;
    }
}
