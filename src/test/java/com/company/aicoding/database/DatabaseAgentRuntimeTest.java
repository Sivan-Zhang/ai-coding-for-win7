package com.company.aicoding.database;

import com.company.aicoding.ai.OpenAiCompatibleClient;
import com.company.aicoding.config.AppConfig;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DatabaseAgentRuntimeTest {
    @Test
    public void exportsFocusedTableDataInsteadOfPriorCountResult() throws Exception {
        String url = "jdbc:h2:mem:focused_export_test;DB_CLOSE_DELAY=-1";
        Class.forName("org.h2.Driver");
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE hotel_orders (id INTEGER PRIMARY KEY, guest_name VARCHAR(40))");
            statement.execute("INSERT INTO hotel_orders VALUES (1, 'Alice')");
            statement.execute("INSERT INTO hotel_orders VALUES (2, 'Bob')");
            statement.execute("INSERT INTO hotel_orders VALUES (3, 'Chen')");
        }
        AppConfig config = new AppConfig(
                "http://127.0.0.1:8000/v1", "", "test", 30, 0.2d, 100,
                true, 200000L, 800000L, true, "org.h2.Driver", "", url,
                "sa", "", "PUBLIC", 1, 30);
        File output = Files.createTempDirectory("focused-db-export").toFile();
        try {
            DatabaseAgentRuntime runtime = new DatabaseAgentRuntime(config,
                    new OpenAiCompatibleClient(config), output);
            DatabaseAgentRuntime.Result result = runtime.run("把数据保存到表格", 
                    "FOCUS_TABLE=HOTEL_ORDERS\nLAST_RESULT_KIND=COUNT\n"
                            + "LAST_READ_SQL=SELECT COUNT(*) FROM HOTEL_ORDERS\n"
                            + "导出规则：COUNT 不是表数据。", null);

            assertEquals(1, result.getArtifacts().size());
            assertEquals("SELECT * FROM HOTEL_ORDERS", result.getLastSql());
            String csv = new String(Files.readAllBytes(result.getArtifacts().get(0).toPath()),
                    StandardCharsets.UTF_8);
            assertTrue(csv.contains("Alice"));
            assertTrue(csv.contains("Chen"));
            assertTrue(result.getAnswer().contains("3 行"));
        } finally {
            File[] files = output.listFiles();
            if (files != null) {
                for (File file : files) {
                    file.delete();
                }
            }
            output.delete();
        }
    }
}
