package com.company.aicoding.config;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Properties;

import static org.junit.Assert.assertEquals;

public class AppConfigTest {
    @Test public void upgradesCachedModelOnceAndKeepsDatabaseSettings() throws Exception {
        File file = temporaryFolder.newFile("model-migration.properties");
        java.util.Properties properties = new java.util.Properties();
        properties.setProperty("api.baseUrl", "http://127.0.0.1:1234/v1");
        properties.setProperty("api.model", "old-model");
        properties.setProperty("api.key", "example");
        properties.setProperty("db.jdbcUrl", "jdbc:h2:mem:migration");
        try (java.io.OutputStream out = new java.io.FileOutputStream(file)) { properties.store(out, "old"); }
        AppConfig migrated = AppConfig.load(file, true);
        org.junit.Assert.assertEquals(AppConfig.DEFAULT_MODEL_GATEWAY, migrated.getApiBaseUrl());
        org.junit.Assert.assertEquals("Qwen3.8-27B", migrated.getModel());
        org.junit.Assert.assertEquals("", migrated.getApiKey());
        org.junit.Assert.assertEquals("jdbc:h2:mem:migration", migrated.getDatabaseJdbcUrl());
        try (java.io.InputStream in = new java.io.FileInputStream(file)) { properties.load(in); }
        properties.setProperty("api.model", "manually-changed");
        try (java.io.OutputStream out = new java.io.FileOutputStream(file)) { properties.store(out, "changed"); }
        org.junit.Assert.assertEquals("manually-changed", AppConfig.load(file, true).getModel());
    }
    @Test public void agentAuthorizationSurvivesCopiesAndStorage()throws Exception{
        AppConfig base=new AppConfig("http://server/v1","","qwen",90,.2,4096,true,0,0);
        assertEquals(false,base.isAutoApproveAgentActions());
        AppConfig updated=base.withAutoApproveAgentActions(true).withThinking(false,"qwen",null).withContextBudget(32768,32768,false).withDigitalDonganTemplateSvnUrl("http://svn/project");
        File file=temporaryFolder.newFile("authorization.properties");updated.save(file);assertEquals(true,AppConfig.load(file).isAutoApproveAgentActions());
    }
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void savesAndLoadsConfiguration() throws Exception {
        File file = temporaryFolder.newFile("config.properties");
        AppConfig original = new AppConfig("http://server:8000/v1/", "secret", "Qwen3-32B",
                90, 0.3d, 4096, true, 1234L, 5678L);

        original.save(file);
        AppConfig loaded = AppConfig.load(file);

        assertEquals("http://server:8000/v1", loaded.getApiBaseUrl());
        assertEquals("secret", loaded.getApiKey());
        assertEquals("Qwen3-32B", loaded.getModel());
        assertEquals(90, loaded.getTimeoutSeconds());
        assertEquals(0.3d, loaded.getTemperature(), 0.0001d);
        assertEquals(4096, loaded.getMaxTokens());
        assertEquals(true, loaded.isDisableQwenThinking());
        assertEquals(1234L, loaded.getMaxFileBytes());
        assertEquals(5678L, loaded.getMaxTotalBytes());
    }

    @Test
    public void savesAndLoadsReadOnlyDatabaseConfiguration() throws Exception {
        File file = temporaryFolder.newFile("database-config.properties");
        AppConfig original = new AppConfig("http://server/v1", "", "Qwen3-32B",
                60, 0.2d, 8192, true, 1000L, 2000L,
                true, "com.mysql.cj.jdbc.Driver", "C:/drivers/mysql.jar",
                "jdbc:mysql://db:3306/hr", "reader", "password", "hr", 100, 15);

        original.save(file);
        AppConfig loaded = AppConfig.load(file);

        assertEquals(true, loaded.isDatabaseEnabled());
        assertEquals("com.mysql.cj.jdbc.Driver", loaded.getDatabaseDriverClass());
        assertEquals("C:/drivers/mysql.jar", loaded.getDatabaseDriverJar());
        assertEquals("jdbc:mysql://db:3306/hr", loaded.getDatabaseJdbcUrl());
        assertEquals("reader", loaded.getDatabaseUsername());
        assertEquals("password", loaded.getDatabasePassword());
        assertEquals("hr", loaded.getDatabaseSchema());
        assertEquals(100, loaded.getDatabaseMaxRows());
        assertEquals(15, loaded.getDatabaseQueryTimeoutSeconds());
    }

    @Test
    public void fallsBackToSafeOutputTokenLimitForClearlyInvalidValue() {
        AppConfig config = new AppConfig("http://server/v1", "", "Qwen3-32B",
                60, 0.2d, 819200, true, 1000L, 2000L);

        assertEquals(8192, config.getMaxTokens());
    }

    @Test
    public void savesAndLoadsCodingConventionDocumentPath() throws Exception {
        File file = temporaryFolder.newFile("convention-config.properties");
        AppConfig original = new AppConfig("http://server/v1", "", "Qwen3-32B",
                60, 0.2d, 8192, true, 1000L, 2000L,
                false, "", "", "", "", "", "", 200, 30,
                6, 30000, "C:/standards/naming-rules.docx");

        original.save(file);
        AppConfig loaded = AppConfig.load(file);

        assertEquals("C:/standards/naming-rules.docx", loaded.getCodingConventionDocumentPath());
    }

    @Test
    public void savesAndLoadsManualUiScale() throws Exception {
        File file = temporaryFolder.newFile("ui-scale-config.properties");
        AppConfig original = new AppConfig("http://server/v1", "", "Qwen3-32B",
                60, 0.2d, 8192, true, 1000L, 2000L,
                false, "", "", "", "", "", "", 200, 30,
                6, 30000, "", 150);

        original.save(file);
        assertEquals(150, AppConfig.load(file).getUiScalePercent());
    }

    @Test
    public void savesAndLoadsExplicitDatabaseType() throws Exception {
        File file = temporaryFolder.newFile("database-type.properties");
        AppConfig original = new AppConfig("http://server/v1", "", "Qwen3-32B",
                60, 0.2d, 8192, true, 1000L, 2000L,
                true, "oracle.jdbc.OracleDriver", "C:/drivers/ojdbc6.jar",
                "jdbc:oracle:thin:@10.0.0.8:1521:ORCL", "reader", "", "", 200, 30,
                6, 30000, "", 100, "ORACLE_11G");

        original.save(file);
        assertEquals("ORACLE_11G", AppConfig.load(file).getDatabaseType());
    }

    @Test
    public void savesAndLoadsDigitalDonganTemplateSvnUrl() throws Exception {
        File file = temporaryFolder.newFile("template-svn.properties");
        AppConfig original = new AppConfig("http://server/v1", "", "Qwen3-32B",
                60, 0.2d, 8192, true, 1000L, 2000L,
                false, "", "", "", "", "", "", 200, 30,
                6, 30000, "", 100, "", "http://svn.example.local/templates/digital-dongan");

        original.save(file);

        assertEquals("http://svn.example.local/templates/digital-dongan",
                AppConfig.load(file).getDigitalDonganTemplateSvnUrl());
    }

    @Test
    public void remembersTemplateAddressChosenAtProjectCreation() {
        AppConfig original = new AppConfig("http://server/v1", "", "Qwen3-32B",
                60, 0.2d, 8192, true, 1000L, 2000L);

        AppConfig changed = original.withDigitalDonganTemplateSvnUrl("http://svn.example.local/new-template");

        assertEquals("http://svn.example.local/new-template", changed.getDigitalDonganTemplateSvnUrl());
        assertEquals(original.getApiBaseUrl(), changed.getApiBaseUrl());
    }
    @Test public void contextBudgetSurvivesSettingsThinkingAndTemplateCopies() throws Exception {
        AppConfig original=AppConfig.load(new File(temporaryFolder.getRoot(),"none.properties"))
                .withContextBudget(131072,65536,false).withThinking(true,"flat",null)
                .withDigitalDonganTemplateSvnUrl("http://svn/template");
        File saved=temporaryFolder.newFile("token-budget.properties");original.save(saved);
        AppConfig loaded=AppConfig.load(saved);
        assertEquals(131072,loaded.getContextWindowTokens());assertEquals(65536,loaded.getModelWindowTokens());
        assertEquals(false,loaded.isAutoDetectModelWindow());assertEquals("flat",loaded.getThinkingParameterFormat());
    }

    @Test
    public void migratesLegacyDemoDatabaseCredentials() throws Exception {
        File file = temporaryFolder.newFile("legacy-demo.properties");
        Properties properties = new Properties();
        properties.setProperty("db.driverClass", "org.h2.Driver");
        properties.setProperty("db.jdbcUrl",
                "jdbc:h2:file:./demo-database/leave-db;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        properties.setProperty("db.username", "readonly_user");
        properties.setProperty("db.password", "old-password");
        FileOutputStream output = new FileOutputStream(file);
        try {
            properties.store(output, "test");
        } finally {
            output.close();
        }

        AppConfig loaded = AppConfig.load(file);
        assertEquals("jdbc:h2:file:./demo-database/dongan-codewise-demo-v2;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
                loaded.getDatabaseJdbcUrl());
        assertEquals("sa", loaded.getDatabaseUsername());
        assertEquals("", loaded.getDatabasePassword());
        assertEquals("PUBLIC", loaded.getDatabaseSchema());
    }
}
