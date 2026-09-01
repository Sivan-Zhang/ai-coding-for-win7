package com.company.aicoding.database;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Creates a small local H2 database for offline UI and query-flow testing. */
public final class DemoDatabaseInitializer {
    public static final String DEFAULT_JDBC_URL =
            "jdbc:h2:file:./demo-database/ai-coding-for-win7-demo-v1;MODE=MySQL;DATABASE_TO_LOWER=TRUE";
    public static final String DEFAULT_DRIVER_CLASS = "org.h2.Driver";

    private DemoDatabaseInitializer() {
    }

    public static void ensureDatabase() throws SQLException {
        ensureDatabase(DEFAULT_JDBC_URL);
    }

    public static void ensureDatabase(String jdbcUrl) throws SQLException {
        try {
            Class.forName(DEFAULT_DRIVER_CLASS);
        } catch (ClassNotFoundException ex) {
            throw new SQLException("演示数据库驱动未打包到当前 JAR。", ex);
        }
        String path = jdbcUrl == null ? "" : jdbcUrl;
        if (path.startsWith("jdbc:h2:file:")) {
            File directory = new File("demo-database");
            if (!directory.isDirectory() && !directory.mkdirs()) {
                throw new SQLException("无法创建本地演示数据库目录：" + directory.getAbsolutePath());
            }
        }
        try (Connection connection = DriverManager.getConnection(path, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS employee_leave ("
                    + "id INT PRIMARY KEY, employee_name VARCHAR(100) NOT NULL, "
                    + "department VARCHAR(100), annual_leave_total INT NOT NULL, "
                    + "annual_leave_used INT NOT NULL, sick_leave_used INT NOT NULL, "
                    + "last_updated DATE NOT NULL)");
            statement.execute("MERGE INTO employee_leave KEY(id) VALUES "
                    + "(1, '张三', '研发部', 15, 6, 1, DATE '2026-07-15'),"
                    + "(2, '李四', '人事部', 10, 3, 0, DATE '2026-07-15'),"
                    + "(3, '王芳', '财务部', 15, 12, 2, DATE '2026-07-15')");
        }
    }

    public static void main(String[] args) throws Exception {
        ensureDatabase();
        System.out.println("Demo database initialized: " + new File("demo-database").getAbsolutePath());
        System.out.println("JDBC URL: " + DEFAULT_JDBC_URL);
    }
}
