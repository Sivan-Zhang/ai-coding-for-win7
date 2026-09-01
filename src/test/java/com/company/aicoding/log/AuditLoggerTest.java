package com.company.aicoding.log;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AuditLoggerTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void writesSanitizedSingleLineLogWithoutSecrets() throws Exception {
        File logFile = new File(temporaryFolder.newFolder("logs"), "audit.log");
        AuditLogger logger = new AuditLogger(logFile);

        logger.log("api_test", "Authorization: Bearer secret-token\napiKey=abc123\tpath=src/Demo.java");

        String content = new String(Files.readAllBytes(logFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(content.contains("[api_test]"));
        assertTrue(content.contains("Bearer ***"));
        assertTrue(content.contains("apiKey=***"));
        assertTrue(content.contains("path=src/Demo.java"));
        assertFalse(content.contains("secret-token"));
        assertFalse(content.contains("abc123"));
        assertFalse(content.contains("\t"));
    }
}
