package com.company.aicoding.database;

import com.company.aicoding.config.AppConfig;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class DatabaseQueryServiceTest {
    @Test
    public void previewsDataAndDetailedColumnsWithoutWildcardLeakage() throws Exception {
        String url = "jdbc:h2:mem:table_preview;DB_CLOSE_DELAY=-1";
        try (Connection c = DriverManager.getConnection(url, "sa", ""); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE TEST_A (ID INT PRIMARY KEY, TITLE VARCHAR(64) NOT NULL)");
            s.execute("CREATE TABLE TESTXA (OTHER INT)");
            s.execute("COMMENT ON COLUMN TEST_A.TITLE IS '标题'");
            s.execute("INSERT INTO TEST_A VALUES (1, '示例')");
        }
        AppConfig config = new AppConfig("http://localhost/v1", "", "test", 30, .2, 100,
                true, 200000, 800000, false, "org.h2.Driver", "", url, "sa", "", "PUBLIC", 200, 30);
        DatabaseQueryService service = new DatabaseQueryService(config);
        DatabaseCatalog catalog = service.readCatalog();
        assertEquals(1, service.previewTable(catalog, "TEST_A").getRowCount());
        DatabaseQueryResult fields = service.previewColumns(catalog, "TEST_A");
        assertEquals(2, fields.getRowCount());
        assertEquals("64", fields.getRows().get(1).get(2));
        assertEquals("标题", fields.getRows().get(1).get(7));
        assertEquals("是", fields.getRows().get(0).get(4));
        try { service.previewTable(catalog, "MISSING"); fail("Unknown table must be rejected"); }
        catch (java.io.IOException expected) { }
    }
    @Test
    public void executesReadOnlyQueryAgainstLocalDemoDatabase() throws Exception {
        String url = "jdbc:h2:mem:query_service_test;DB_CLOSE_DELAY=-1";
        DemoDatabaseInitializer.ensureDatabase(url);
        AppConfig config = new AppConfig(
                "http://127.0.0.1:8000/v1", "", "test", 30, 0.2d, 100,
                true, 200000L, 800000L, true, "org.h2.Driver", "", url,
                "sa", "", "PUBLIC", 200, 30);

        DatabaseQueryResult result = new DatabaseQueryService(config).executeReadOnly(
                "SELECT employee_name, annual_leave_total - annual_leave_used AS remaining "
                        + "FROM employee_leave WHERE employee_name = '张三'");

        assertEquals(1, result.getRowCount());
        assertTrue(result.toDisplayText().contains("张三"));
        assertTrue(result.toDisplayText().contains("9"));

        DatabaseSchema schema = new DatabaseQueryService(config).readSchema();
        assertEquals(1, schema.getTableCount());
        assertTrue(schema.toPromptText().toLowerCase().contains("employee_leave"));
        assertTrue(schema.toPromptTextForQuestion("查询 employee_leave 中张三的记录")
                .contains("只优先在这些表中查询"));
    }

    @Test
    public void estimatesAndExecutesConfirmedWriteOperation() throws Exception {
        String url = "jdbc:h2:mem:write_service_test;DB_CLOSE_DELAY=-1";
        DemoDatabaseInitializer.ensureDatabase(url);
        AppConfig config = new AppConfig(
                "http://127.0.0.1:8000/v1", "", "test", 30, 0.2d, 100,
                true, 200000L, 800000L, true, "org.h2.Driver", "", url,
                "sa", "", "PUBLIC", 200, 30);
        DatabaseQueryService service = new DatabaseQueryService(config);
        DatabaseOperation update = SqlSafetyValidator.validateOperation(
                "UPDATE employee_leave SET annual_leave_used = 2 WHERE employee_name = '张三'");

        assertEquals(1, service.estimateAffectedRows(update));
        assertEquals(1, service.executeWrite(update));
        DatabaseQueryResult result = service.executeReadOnly(
                "SELECT annual_leave_used FROM employee_leave WHERE employee_name = '张三'");
        assertEquals("2", result.getRows().get(0).get(0));
    }

    @Test
    public void readOnlyModeStillAllowsQueriesButBlocksWrites() throws Exception {
        String url = "jdbc:h2:mem:read_only_mode_test;DB_CLOSE_DELAY=-1";
        DemoDatabaseInitializer.ensureDatabase(url);
        AppConfig config = new AppConfig(
                "http://127.0.0.1:8000/v1", "", "test", 30, 0.2d, 100,
                true, 200000L, 800000L, false, "org.h2.Driver", "", url,
                "sa", "", "PUBLIC", 200, 30);
        DatabaseQueryService service = new DatabaseQueryService(config);
        assertEquals(3, service.executeReadOnly("SELECT * FROM employee_leave").getRowCount());
        try {
            service.executeWrite(SqlSafetyValidator.validateOperation(
                    "UPDATE employee_leave SET annual_leave_used = 3 WHERE employee_name = '张三'"));
            fail("Read-only mode must reject a write operation");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("只查询模式"));
        }
    }

    @Test
    public void executesConfirmedCreateAndDropTableOperations() throws Exception {
        String url = "jdbc:h2:mem:ddl_service_test;DB_CLOSE_DELAY=-1";
        AppConfig config = new AppConfig(
                "http://127.0.0.1:8000/v1", "", "test", 30, 0.2d, 100,
                true, 200000L, 800000L, true, "org.h2.Driver", "", url,
                "sa", "", "PUBLIC", 200, 30);
        DatabaseQueryService service = new DatabaseQueryService(config);

        DatabaseOperation create = SqlSafetyValidator.validateOperation(
                "CREATE TABLE test_people (id INTEGER PRIMARY KEY, name VARCHAR(100))");
        service.executeWrite(create);
        assertEquals(1, service.readSchema().getTableCount());

        DatabaseOperation drop = SqlSafetyValidator.validateOperation("DROP TABLE test_people");
        service.executeWrite(drop);
        assertEquals(0, service.readSchema().getTableCount());
    }

    @Test
    public void indexesMoreThanThreeHundredTablesAndLoadsOnlySelectedColumns() throws Exception {
        String url = "jdbc:h2:mem:large_catalog_test;DB_CLOSE_DELAY=-1";
        Class.forName("org.h2.Driver");
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            for (int i = 1; i <= 325; i++) {
                statement.execute("CREATE TABLE business_table_" + i + " (id INTEGER, title VARCHAR(40))");
            }
        }
        AppConfig config = new AppConfig(
                "http://127.0.0.1:8000/v1", "", "test", 30, 0.2d, 100,
                true, 200000L, 800000L, true, "org.h2.Driver", "", url,
                "sa", "", "PUBLIC", 200, 30);
        DatabaseQueryService service = new DatabaseQueryService(config);

        DatabaseCatalog catalog = service.readCatalog();
        assertEquals(325, catalog.getTableCount());
        DatabaseSchema selected = service.readSchema(catalog,
                Arrays.asList("BUSINESS_TABLE_2", "BUSINESS_TABLE_324"));
        assertEquals(2, selected.getTableCount());
        assertTrue(selected.toPromptText().contains("TITLE"));
    }

    @Test
    public void findsPersonnelTablesFromChineseBusinessWording() {
        DatabaseCatalog catalog = new DatabaseCatalog(null, "PUBLIC", Arrays.asList(
                "DA_ENTRY_PERSONNEL", "DA_WORKPERSON", "DA_CANTEEN_INFO", "SYS_USER", "DA_CLOCKIN"), false);

        assertTrue(catalog.findLikelyTables("有没有人员信息表", 12).contains("DA_ENTRY_PERSONNEL"));
        assertTrue(catalog.findLikelyTables("有没有人员信息表", 12).contains("DA_WORKPERSON"));
    }

    @Test
    public void exportsAllRowsWithoutUsingThePreviewRowLimit() throws Exception {
        String url = "jdbc:h2:mem:full_export_test;DB_CLOSE_DELAY=-1";
        Class.forName("org.h2.Driver");
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE export_rows (id INTEGER PRIMARY KEY, title VARCHAR(40))");
            for (int i = 1; i <= 7; i++) {
                statement.execute("INSERT INTO export_rows VALUES (" + i + ", 'row-" + i + "')");
            }
        }
        AppConfig config = new AppConfig(
                "http://127.0.0.1:8000/v1", "", "test", 30, 0.2d, 100,
                true, 200000L, 800000L, true, "org.h2.Driver", "", url,
                "sa", "", "PUBLIC", 2, 30);
        DatabaseQueryService service = new DatabaseQueryService(config);
        assertEquals(2, service.executeReadOnly("SELECT * FROM export_rows ORDER BY id").getRowCount());

        File csv = File.createTempFile("ai-coding-full-export", ".csv");
        try {
            DatabaseQueryService.ExportStats stats = service.exportReadOnlyToCsv(
                    "SELECT * FROM export_rows ORDER BY id", csv);
            String content = new String(Files.readAllBytes(csv.toPath()), StandardCharsets.UTF_8);
            assertEquals(7, stats.getRowCount());
            assertTrue(content.contains("row-7"));
        } finally {
            csv.delete();
        }
    }
}
