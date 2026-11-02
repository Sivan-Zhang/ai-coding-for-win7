package com.company.aicoding.database;

import com.company.aicoding.config.AppConfig;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

public class DatabaseQueryService {
    private static final int MAX_CATALOG_TABLES = 50000;
    private static final int MAX_COLUMNS_PER_TABLE = 120;
    private static final int MAX_CELL_CHARS = 4000;
    private static final int MAX_RESULT_CHARS = 500000;

    private final AppConfig config;
    private Driver loadedDriver;
    private URLClassLoader driverClassLoader;

    /** Statistics for a streaming export.  The preview limit is deliberately not used here. */
    public static final class ExportStats {
        private final long rowCount;
        private final long elapsedMillis;

        private ExportStats(long rowCount, long elapsedMillis) {
            this.rowCount = rowCount;
            this.elapsedMillis = elapsedMillis;
        }

        public long getRowCount() {
            return rowCount;
        }

        public long getElapsedMillis() {
            return elapsedMillis;
        }
    }

    public DatabaseQueryService(AppConfig config) {
        this.config = config;
    }

    public String testConnection() throws SQLException, IOException {
        try (Connection connection = openConnection(true)) {
            DatabaseMetaData metadata = connection.getMetaData();
            return metadata.getDatabaseProductName() + " " + metadata.getDatabaseProductVersion();
        }
    }

    public DatabaseSchema readSchema() throws SQLException, IOException {
        DatabaseCatalog catalog = readCatalog();
        return readSchemaInternal(catalog, catalog.getTableNames(), Integer.MAX_VALUE);
    }

    public DatabaseCatalog readCatalog() throws SQLException, IOException {
        try (Connection connection = openConnection(true)) {
            DatabaseMetaData metadata = connection.getMetaData();
            String catalog = connection.getCatalog();
            Set<String> candidates = new LinkedHashSet<String>();
            addSchemaCandidate(candidates, config.getDatabaseSchema());
            try {
                addSchemaCandidate(candidates, connection.getSchema());
            } catch (SQLException ignored) {
                // Older enterprise drivers may not implement Connection#getSchema().
            } catch (LinkageError ignored) {
                // Oracle 11g's ojdbc6 predates Connection#getSchema and throws AbstractMethodError.
            }
            addSchemaCandidate(candidates, config.getDatabaseUsername());

            if (candidates.isEmpty()) {
                return readCatalog(metadata, catalog, null);
            }
            DatabaseCatalog firstEmpty = null;
            for (String candidate : candidates) {
                String resolved = resolveSchemaName(metadata, catalog, candidate);
                DatabaseCatalog inventory = readCatalog(metadata, catalog, resolved);
                if (inventory.getTableCount() > 0) {
                    return inventory;
                }
                if (firstEmpty == null) {
                    firstEmpty = inventory;
                }
            }
            return firstEmpty == null
                    ? new DatabaseCatalog(catalog, null, new ArrayList<String>(), false) : firstEmpty;
        }
    }

    private DatabaseCatalog readCatalog(DatabaseMetaData metadata, String catalog, String schemaName)
            throws SQLException {
        List<String> names = new ArrayList<String>();
        boolean truncated = false;
        String[] tableTypes = new String[]{"TABLE", "VIEW"};
        try (ResultSet tables = metadata.getTables(catalog, schemaName, "%", tableTypes)) {
            while (tables.next()) {
                String tableName = tables.getString("TABLE_NAME");
                if (tableName == null || tableName.trim().length() == 0 || tableName.startsWith("##")) {
                    continue;
                }
                if (names.size() >= MAX_CATALOG_TABLES) {
                    truncated = true;
                    break;
                }
                names.add(tableName);
            }
        }
        return new DatabaseCatalog(catalog, schemaName, names, truncated);
    }

    public DatabaseSchema readSchema(DatabaseCatalog catalogInfo, List<String> requestedTables)
            throws SQLException, IOException {
        return readSchemaInternal(catalogInfo, requestedTables, 30);
    }

    private DatabaseSchema readSchemaInternal(DatabaseCatalog catalogInfo, List<String> requestedTables, int maximum)
            throws SQLException, IOException {
        if (catalogInfo == null || requestedTables == null || requestedTables.isEmpty()) {
            return new DatabaseSchema();
        }
        List<String> selected = catalogInfo.validateSelectedTables(requestedTables, maximum);
        if (selected.isEmpty()) {
            return new DatabaseSchema();
        }
        try (Connection connection = openConnection(true)) {
            return readSelectedSchema(connection.getMetaData(), catalogInfo.getCatalogName(),
                    catalogInfo.getSchemaName(), selected);
        }
    }

    private DatabaseSchema readSelectedSchema(DatabaseMetaData metadata, String catalog, String schemaName,
                                               List<String> selectedTableNames) throws SQLException {
        DatabaseSchema schema = new DatabaseSchema();
        Map<String, DatabaseSchema.TableSchema> tablesByName =
                new LinkedHashMap<String, DatabaseSchema.TableSchema>();
        for (String tableName : selectedTableNames) {
            DatabaseSchema.TableSchema table = new DatabaseSchema.TableSchema(tableName);
            schema.addTable(table);
            tablesByName.put(tableName, table);
            tablesByName.put(tableName.toUpperCase(java.util.Locale.ENGLISH), table);
        }
        if (tablesByName.isEmpty()) {
            return schema;
        }

        Map<DatabaseSchema.TableSchema, Integer> columnCounts =
                new HashMap<DatabaseSchema.TableSchema, Integer>();
        if (isOracle(metadata) && schemaName != null) {
            readOracleColumns(metadata.getConnection(), schemaName, selectedTableNames,
                    tablesByName, columnCounts);
            return schema;
        }

        // Only fetch columns for the model-selected tables. This keeps large DM/Oracle schemas
        // responsive and prevents unrelated metadata from entering the model context.
        for (String tableName : selectedTableNames) {
            try (ResultSet columns = metadata.getColumns(catalog, schemaName, tableName, "%")) {
                while (columns.next()) {
                    addColumn(tablesByName, columnCounts, columns.getString("TABLE_NAME"),
                            columns.getString("COLUMN_NAME"), columns.getString("TYPE_NAME"));
                }
            }
        }
        return schema;
    }

    private void readOracleColumns(Connection connection, String schemaName, List<String> tableNames,
                                   Map<String, DatabaseSchema.TableSchema> tablesByName,
                                   Map<DatabaseSchema.TableSchema, Integer> columnCounts) throws SQLException {
        // Oracle limits IN lists to 1000 expressions. Batch the compatibility read so the public
        // schema API also works for accounts with thousands of objects.
        for (int start = 0; start < tableNames.size(); start += 900) {
            int end = Math.min(tableNames.size(), start + 900);
            readOracleColumnBatch(connection, schemaName, tableNames.subList(start, end),
                    tablesByName, columnCounts);
        }
    }

    private void readOracleColumnBatch(Connection connection, String schemaName, List<String> tableNames,
                                       Map<String, DatabaseSchema.TableSchema> tablesByName,
                                       Map<DatabaseSchema.TableSchema, Integer> columnCounts) throws SQLException {
        boolean ownSchema = schemaName.equalsIgnoreCase(config.getDatabaseUsername());
        StringBuilder sql = new StringBuilder("SELECT TABLE_NAME, COLUMN_NAME, DATA_TYPE FROM ")
                .append(ownSchema ? "USER_TAB_COLUMNS WHERE TABLE_NAME IN ("
                        : "ALL_TAB_COLUMNS WHERE OWNER = ? AND TABLE_NAME IN (");
        for (int i = 0; i < tableNames.size(); i++) {
            if (i > 0) {
                sql.append(',');
            }
            sql.append('?');
        }
        sql.append(") ORDER BY TABLE_NAME, COLUMN_ID");
        try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            statement.setQueryTimeout(config.getDatabaseQueryTimeoutSeconds());
            // Oracle's default row-prefetch is very small. A schema with thousands of columns
            // otherwise spends most of its time on network round trips rather than data transfer.
            statement.setFetchSize(500);
            int parameter = 1;
            if (!ownSchema) {
                statement.setString(parameter++, schemaName.toUpperCase(java.util.Locale.ENGLISH));
            }
            for (int i = 0; i < tableNames.size(); i++) {
                statement.setString(parameter++, tableNames.get(i));
            }
            try (ResultSet columns = statement.executeQuery()) {
                while (columns.next()) {
                    addColumn(tablesByName, columnCounts, columns.getString(1),
                            columns.getString(2), columns.getString(3));
                }
            }
        }
    }

    private void addColumn(Map<String, DatabaseSchema.TableSchema> tablesByName,
                           Map<DatabaseSchema.TableSchema, Integer> columnCounts,
                           String tableName, String columnName, String typeName) {
        DatabaseSchema.TableSchema table = tableName == null ? null : tablesByName.get(tableName);
        if (table == null && tableName != null) {
            table = tablesByName.get(tableName.toUpperCase(java.util.Locale.ENGLISH));
        }
        if (table == null) {
            return;
        }
        Integer count = columnCounts.get(table);
        int value = count == null ? 0 : count.intValue();
        if (value >= MAX_COLUMNS_PER_TABLE) {
            return;
        }
        table.addColumn(columnName, typeName);
        columnCounts.put(table, Integer.valueOf(value + 1));
    }

    private boolean isOracle(DatabaseMetaData metadata) throws SQLException {
        String product = metadata.getDatabaseProductName();
        return product != null && product.toLowerCase(java.util.Locale.ENGLISH).contains("oracle");
    }

    private void addSchemaCandidate(Set<String> candidates, String value) {
        String clean = blankToNull(value);
        if (clean == null) {
            return;
        }
        candidates.add(clean);
        candidates.add(clean.toUpperCase(java.util.Locale.ENGLISH));
    }

    private String resolveSchemaName(DatabaseMetaData metadata, String catalog, String configured)
            throws SQLException {
        if (configured == null) {
            return null;
        }
        if (metadata.storesUpperCaseIdentifiers()) {
            return configured.toUpperCase(java.util.Locale.ENGLISH);
        }
        if (metadata.storesLowerCaseIdentifiers()) {
            return configured.toLowerCase(java.util.Locale.ENGLISH);
        }
        return configured;
    }

    public DatabaseQueryResult executeReadOnly(String sql) throws SQLException, IOException {
        String safeSql = SqlSafetyValidator.validateReadOnly(sql);
        long start = System.currentTimeMillis();
        List<String> columns = new ArrayList<String>();
        List<List<String>> rows = new ArrayList<List<String>>();
        boolean truncated = false;
        int currentChars = 0;

        try (Connection connection = openConnection(true);
             Statement statement = connection.createStatement()) {
            statement.setMaxRows(config.getDatabaseMaxRows());
            statement.setQueryTimeout(config.getDatabaseQueryTimeoutSeconds());
            try (ResultSet resultSet = statement.executeQuery(safeSql)) {
                ResultSetMetaData metadata = resultSet.getMetaData();
                for (int i = 1; i <= metadata.getColumnCount(); i++) {
                    columns.add(metadata.getColumnLabel(i));
                }
                while (resultSet.next()) {
                    List<String> row = new ArrayList<String>();
                    for (int i = 1; i <= metadata.getColumnCount(); i++) {
                        String value = valueOf(resultSet.getObject(i));
                        currentChars += value.length();
                        row.add(value);
                    }
                    if (currentChars > MAX_RESULT_CHARS) {
                        truncated = true;
                        break;
                    }
                    rows.add(row);
                    if (rows.size() >= config.getDatabaseMaxRows()) {
                        truncated = true;
                        break;
                    }
                }
                if (rows.size() >= config.getDatabaseMaxRows()) {
                    truncated = true;
                }
            }
        }
        return new DatabaseQueryResult(columns, rows, truncated, System.currentTimeMillis() - start);
    }

    /** Uses catalog-validated names and the driver's identifier quoting, never user SQL. */
    public DatabaseQueryResult previewTable(DatabaseCatalog catalog, String name) throws SQLException, IOException {
        if (!catalog.getTableNames().contains(name)) throw new IOException("表不在当前数据库目录中");
        String qualified;
        try (Connection connection = openConnection(true)) {
            String quote = connection.getMetaData().getIdentifierQuoteString().trim();
            qualified = quoteIdentifier(name, quote);
            String schema = catalog.getSchemaName();
            if (schema != null && !schema.isEmpty()) qualified = quoteIdentifier(schema, quote) + "." + qualified;
            else if (catalog.getCatalogName() != null && !catalog.getCatalogName().isEmpty())
                qualified = quoteIdentifier(catalog.getCatalogName(), quote) + "." + qualified;
        }
        return executeReadOnly("SELECT * FROM " + qualified);
    }

    private String quoteIdentifier(String name, String quote) throws IOException {
        if (quote.length() == 0) {
            if (!name.matches("[\\p{L}_][\\p{L}\\p{N}_$]*")) throw new IOException("驱动不支持此表名的引用方式");
            return name;
        }
        return quote + name.replace(quote, quote + quote) + quote;
    }

    public DatabaseQueryResult previewColumns(DatabaseCatalog catalog, String name) throws SQLException, IOException {
        if (!catalog.getTableNames().contains(name)) throw new IOException("表不在当前数据库目录中");
        List<List<String>> rows = new ArrayList<List<String>>();
        try (Connection connection = openConnection(true)) {
            DatabaseMetaData metadata = connection.getMetaData();
            Set<String> primary = new java.util.HashSet<String>();
            try (ResultSet keys = metadata.getPrimaryKeys(catalog.getCatalogName(), catalog.getSchemaName(), name)) {
                while (keys.next()) primary.add(keys.getString("COLUMN_NAME"));
            } catch (SQLException ignored) { /* Some restricted accounts cannot read key metadata. */ }
            String escape = metadata.getSearchStringEscape();
            String pattern = name;
            if (escape != null && !escape.isEmpty()) pattern = name.replace(escape, escape + escape).replace("_", escape + "_").replace("%", escape + "%");
            try (ResultSet columns = metadata.getColumns(catalog.getCatalogName(), catalog.getSchemaName(), pattern, "%")) {
                while (columns.next()) {
                    if (!name.equals(columns.getString("TABLE_NAME"))) continue;
                    String field = columns.getString("COLUMN_NAME");
                    rows.add(java.util.Arrays.asList(field, columns.getString("TYPE_NAME"),
                            columns.getString("COLUMN_SIZE"), columns.getString("DECIMAL_DIGITS"),
                            primary.contains(field) ? "是" : "", columns.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls ? "否" : "是",
                            columns.getString("COLUMN_DEF"), columns.getString("REMARKS")));
                }
            }
        }
        return new DatabaseQueryResult(java.util.Arrays.asList("字段名", "类型", "长度 / 精度", "小数位", "主键", "允许空值", "默认值", "注释"), rows, false, 0);
    }

    /**
     * Re-runs a verified read-only statement and streams every returned row to CSV.  This is kept
     * separate from {@link #executeReadOnly(String)}: its 200-row-style preview limit protects the
     * Swing UI, while an explicit user export must not silently lose rows or consume model context.
     */
    public ExportStats exportReadOnlyToCsv(String sql, File outputFile) throws SQLException, IOException {
        if (outputFile == null) {
            throw new IOException("导出目标不能为空。");
        }
        String safeSql = SqlSafetyValidator.validateReadOnly(sql);
        File target = outputFile.getCanonicalFile();
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("无法创建导出目录：" + parent.getAbsolutePath());
        }
        long start = System.currentTimeMillis();
        long rows = 0;
        try (Connection connection = openConnection(true);
             Statement statement = connection.createStatement();
             BufferedWriter writer = Files.newBufferedWriter(target.toPath(), StandardCharsets.UTF_8,
                     StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                     StandardOpenOption.WRITE)) {
            statement.setQueryTimeout(config.getDatabaseQueryTimeoutSeconds());
            try {
                statement.setFetchSize(500);
            } catch (SQLException ignored) {
                // Older Oracle/DM drivers may ignore fetch-size hints; export remains valid.
            }
            try (ResultSet resultSet = statement.executeQuery(safeSql)) {
                ResultSetMetaData metadata = resultSet.getMetaData();
                List<String> columns = new ArrayList<String>();
                for (int i = 1; i <= metadata.getColumnCount(); i++) {
                    columns.add(metadata.getColumnLabel(i));
                }
                writer.write('\uFEFF');
                writeCsvRow(writer, columns);
                while (resultSet.next()) {
                    List<String> row = new ArrayList<String>();
                    for (int i = 1; i <= metadata.getColumnCount(); i++) {
                        row.add(fullValueOf(resultSet.getObject(i)));
                    }
                    writeCsvRow(writer, row);
                    rows++;
                }
            }
        }
        return new ExportStats(rows, System.currentTimeMillis() - start);
    }

    private void writeCsvRow(BufferedWriter writer, List<String> values) throws IOException {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                writer.write(',');
            }
            String value = values.get(i) == null ? "" : values.get(i);
            writer.write('"');
            writer.write(value.replace("\"", "\"\""));
            writer.write('"');
        }
        writer.newLine();
    }

    public int estimateAffectedRows(DatabaseOperation operation) throws SQLException, IOException {
        if (operation == null || operation.getImpactPreviewSql().length() == 0) {
            return -1;
        }
        DatabaseQueryResult result = executeReadOnly(operation.getImpactPreviewSql());
        if (result.getRowCount() == 0 || result.getRows().get(0).isEmpty()) {
            return -1;
        }
        try {
            return Integer.parseInt(result.getRows().get(0).get(0));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public int executeWrite(DatabaseOperation operation) throws SQLException, IOException {
        if (operation == null || !operation.requiresConfirmation()) {
            throw new IllegalArgumentException("只能执行已验证并经用户确认的数据库变更操作。" );
        }
        if (!config.isDatabaseEnabled()) {
            throw new IOException("当前数据库连接处于只查询模式。如需修改数据或表结构，请在连接设置中勾选“允许数据修改”。");
        }
        try (Connection connection = openConnection(false);
             Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.setQueryTimeout(config.getDatabaseQueryTimeoutSeconds());
            try {
                statement.execute(operation.getSql());
                int affected = statement.getUpdateCount();
                connection.commit();
                return affected < 0 ? 0 : affected;
            } catch (SQLException ex) {
                try {
                    connection.rollback();
                } catch (SQLException ignored) {
                    // Keep the original error, which is more useful to the user.
                }
                throw ex;
            }
        }
    }

    private Connection openConnection(boolean readOnly) throws SQLException, IOException {
        if (config.getDatabaseJdbcUrl().length() == 0) {
            throw new IOException("数据库 JDBC URL 不能为空。");
        }
        if (DemoDatabaseInitializer.DEFAULT_JDBC_URL.equals(config.getDatabaseJdbcUrl())) {
            // The built-in demo is part of the app experience: create/repair its schema lazily so
            // users do not have to find and press a separate initialization button first.
            DemoDatabaseInitializer.ensureDatabase(config.getDatabaseJdbcUrl());
        }
        Properties properties = new Properties();
        applyConnectionRole(properties, config.getDatabaseJdbcUrl(), config.getDatabaseRole());
        if (config.getDatabaseJdbcUrl().startsWith("jdbc:oracle:")) properties.setProperty("remarksReporting", "true");
        if (config.getDatabaseUsername().length() > 0) {
            properties.setProperty("user", config.getDatabaseUsername());
        }
        if (config.getDatabasePassword().length() > 0) {
            properties.setProperty("password", config.getDatabasePassword());
        }
        Driver driver = loadDriver();
        Connection connection = driver == null
                ? DriverManager.getConnection(config.getDatabaseJdbcUrl(), properties)
                : driver.connect(config.getDatabaseJdbcUrl(), properties);
        if (connection == null) {
            throw new SQLException("没有找到能够处理当前 JDBC URL 的数据库驱动。");
        }
        try {
            connection.setReadOnly(readOnly);
        } catch (SQLException ignored) {
            // Some drivers do not support changing the flag; SQL validation remains mandatory.
        }
        return connection;
    }

    public static void applyConnectionRole(Properties properties, String url, String role) throws IOException {
        if ("NORMAL".equals(role)) return;
        if (!"SYSDBA".equals(role) && !"SYSOPER".equals(role)) throw new IOException("不支持的数据库连接角色。");
        if (!url.startsWith("jdbc:oracle:")) throw new IOException("SYSDBA/SYSOPER 连接角色只适用于 Oracle，请选择 Normal。");
        properties.setProperty("internal_logon", role.toLowerCase(java.util.Locale.ROOT));
    }

    private synchronized Driver loadDriver() throws IOException {
        if (loadedDriver != null) {
            return loadedDriver;
        }
        String driverClass = config.getDatabaseDriverClass();
        String driverJar = config.getDatabaseDriverJar();
        if (driverClass.length() == 0 && driverJar.length() == 0) {
            return null;
        }
        try {
            ClassLoader loader = DatabaseQueryService.class.getClassLoader();
            if (driverJar.length() > 0) {
                File jarFile = new File(driverJar).getCanonicalFile();
                if (!jarFile.isFile()) {
                    File bundled = findCurrentBundledDriver(driverClass);
                    if (bundled == null) {
                        throw new IOException("数据库驱动 JAR 不存在：" + jarFile.getAbsolutePath());
                    }
                    jarFile = bundled;
                }
                driverClassLoader = new URLClassLoader(new URL[]{jarFile.toURI().toURL()}, loader);
                loader = driverClassLoader;
            }
            if (driverClass.length() == 0) {
                throw new IOException("填写了数据库驱动 JAR 后，还需要填写驱动类名。");
            }
            Class<?> type = Class.forName(driverClass, true, loader);
            Object instance = type.getDeclaredConstructor().newInstance();
            if (!(instance instanceof Driver)) {
                throw new IOException("指定的数据库驱动类不是 java.sql.Driver：" + driverClass);
            }
            loadedDriver = (Driver) instance;
            return loadedDriver;
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException("加载数据库驱动失败：" + driverClass, ex);
        }
    }

    private String valueOf(Object value) {
        if (value == null) {
            return "NULL";
        }
        String text = String.valueOf(value);
        if (text.length() > MAX_CELL_CHARS) {
            return text.substring(0, MAX_CELL_CHARS) + "...";
        }
        return text;
    }

    private String fullValueOf(Object value) {
        return value == null ? "NULL" : String.valueOf(value);
    }

    private File findCurrentBundledDriver(String driverClass) throws IOException {
        String relativePath;
        if ("dm.jdbc.driver.DmDriver".equals(driverClass)) {
            relativePath = "drivers/dameng-dm8/DmJdbcDriver8-8.1.5.45.jar";
        } else if ("oracle.jdbc.OracleDriver".equals(driverClass)) {
            relativePath = config.getDatabaseJdbcUrl().startsWith("jdbc:oracle:")
                    ? "drivers/oracle-12c/ojdbc8-12.2.0.1.jar" : "";
        } else {
            return null;
        }
        if (relativePath.length() == 0) {
            return null;
        }
        File candidate = new File(System.getProperty("user.dir"), relativePath).getCanonicalFile();
        return candidate.isFile() ? candidate : null;
    }

    private String blankToNull(String value) {
        return value == null || value.trim().length() == 0 ? null : value.trim();
    }
}
