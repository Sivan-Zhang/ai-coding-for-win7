package com.company.aicoding.log;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.Date;

/** Persistent diagnostic log containing full exception stacks, kept outside the EXE temp folder. */
public final class ErrorLogger {
    private static final long MAX_BYTES = 5L * 1024L * 1024L;
    private static final ErrorLogger DEFAULT = new ErrorLogger(
            new File(AuditLogger.getDefaultLogDirectory(), "error.log"));

    private final File logFile;

    public ErrorLogger(File logFile) {
        this.logFile = logFile;
    }

    public static ErrorLogger getDefault() {
        return DEFAULT;
    }

    public File getLogFile() {
        return logFile;
    }

    public File getLogDirectory() {
        return logFile.getParentFile();
    }

    public synchronized void log(String context, Throwable throwable) {
        try {
            File parent = logFile.getParentFile();
            if (parent != null && !parent.isDirectory()) {
                parent.mkdirs();
            }
            rotateIfNeeded();
            StringBuilder entry = new StringBuilder();
            entry.append("\n================ ")
                    .append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date()))
                    .append(" ================\n")
                    .append("场景：").append(sanitize(context)).append('\n');
            if (throwable == null) {
                entry.append("错误：未知错误\n");
            } else {
                StringWriter stack = new StringWriter();
                throwable.printStackTrace(new PrintWriter(stack));
                entry.append(sanitize(stack.toString())).append('\n');
            }
            Files.write(logFile.toPath(), entry.toString().getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // Diagnostics must never interrupt the application workflow.
        }
    }

    private void rotateIfNeeded() throws IOException {
        if (!logFile.isFile() || logFile.length() < MAX_BYTES) {
            return;
        }
        File previous = new File(logFile.getParentFile(), "error-previous.log");
        Files.move(logFile.toPath(), previous.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private String sanitize(String value) {
        String clean = value == null ? "" : value;
        clean = clean.replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ***");
        clean = clean.replaceAll("(?i)(api[_-]?key\\s*[=:]\\s*)[^\\s,;]+", "$1***");
        return clean;
    }
}
