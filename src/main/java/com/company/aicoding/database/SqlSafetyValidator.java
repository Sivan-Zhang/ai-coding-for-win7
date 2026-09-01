package com.company.aicoding.database;

import java.util.Locale;
import java.util.regex.Pattern;

public final class SqlSafetyValidator {
    private static final Pattern FOR_UPDATE = Pattern.compile("\\bfor\\s+update\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern WRITE_KEYWORD = Pattern.compile(
            "\\b(insert|update|delete|drop|alter|truncate|create|grant|revoke|merge|call|exec|execute|replace|rename|set|use)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DISALLOWED_WRITE_KEYWORD = Pattern.compile(
            "\\b(grant|revoke|merge|call|exec|execute|replace|rename|use)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern INSERT_VALUES = Pattern.compile(
            "(?is)^insert\\s+into\\s+([\\w.$`\\\"\\[\\]]+)\\s*(?:\\([^)]*\\))?\\s*values\\s*\\(.+\\)$");
    private static final Pattern UPDATE = Pattern.compile(
            "(?is)^update\\s+([\\w.$`\\\"\\[\\]]+)\\s+set\\s+.+?\\s+where\\s+(.+)$");
    private static final Pattern DELETE = Pattern.compile(
            "(?is)^delete\\s+from\\s+([\\w.$`\\\"\\[\\]]+)\\s+where\\s+(.+)$");
    private static final Pattern CREATE = Pattern.compile(
            "(?is)^create\\s+(?:or\\s+replace\\s+)?(?:(?:global|local)\\s+temporary\\s+)?"
                    + "(?:table|view|sequence)\\s+.+$|"
                    + "^create\\s+(?:unique\\s+)?index\\s+.+$");
    private static final Pattern ALTER = Pattern.compile("(?is)^alter\\s+table\\s+.+$");
    private static final Pattern DROP = Pattern.compile(
            "(?is)^drop\\s+(?:table|view|index|sequence)\\s+.+$");
    private static final Pattern TRUNCATE = Pattern.compile("(?is)^truncate\\s+table\\s+.+$");

    private SqlSafetyValidator() {
    }

    public static String validateReadOnly(String sql) {
        if (sql == null || sql.trim().length() == 0) {
            throw new IllegalArgumentException("模型没有生成 SQL 查询。");
        }
        String value = normalizeModelWrapper(sql.trim());
        if (value.endsWith(";")) {
            value = value.substring(0, value.length() - 1).trim();
        }
        if (value.indexOf(';') >= 0 || value.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("数据库查询只允许单条 SQL，已拒绝多语句或非法字符。");
        }
        if (value.contains("--") || value.contains("/*") || value.contains("*/")) {
            throw new IllegalArgumentException("数据库查询不允许包含 SQL 注释。");
        }
        String lower = value.toLowerCase(Locale.ENGLISH);
        if (!(lower.startsWith("select ") || lower.equals("select")
                || lower.startsWith("with ") || lower.equals("with"))) {
            throw new IllegalArgumentException("数据库模块只允许 SELECT 或 WITH 查询。");
        }
        if (WRITE_KEYWORD.matcher(value).find() || FOR_UPDATE.matcher(value).find()
                || lower.contains("into outfile") || lower.contains("load data")
                || lower.matches("(?s).*\\binto\\b.*")) {
            throw new IllegalArgumentException("查询包含可能修改数据或锁定数据的语句，已拒绝执行。");
        }
        return value;
    }

    /**
     * Validates exactly one supported CRUD/DDL statement. Procedures, permission changes,
     * comments, batches and unbounded UPDATE/DELETE remain blocked. Every non-read operation
     * is shown to the user and requires confirmation before execution.
     */
    public static DatabaseOperation validateOperation(String sql) {
        String value = normalizeSingleStatement(sql);
        String lower = value.toLowerCase(Locale.ENGLISH);
        if (lower.startsWith("select") || lower.startsWith("with")) {
            return new DatabaseOperation(DatabaseOperation.Type.READ, validateReadOnly(value), "");
        }
        if (DISALLOWED_WRITE_KEYWORD.matcher(value).find()) {
            throw new IllegalArgumentException("数据库操作不允许 DDL、存储过程或权限类 SQL。");
        }
        java.util.regex.Matcher insert = INSERT_VALUES.matcher(value);
        if (insert.matches()) {
            return new DatabaseOperation(DatabaseOperation.Type.INSERT, value, "");
        }
        java.util.regex.Matcher update = UPDATE.matcher(value);
        if (update.matches()) {
            String where = update.group(2).trim();
            validateBoundedWhere(where, "更新");
            return new DatabaseOperation(DatabaseOperation.Type.UPDATE, value,
                    "SELECT COUNT(*) AS affected_rows FROM " + update.group(1) + " WHERE " + where);
        }
        java.util.regex.Matcher delete = DELETE.matcher(value);
        if (delete.matches()) {
            String where = delete.group(2).trim();
            validateBoundedWhere(where, "删除");
            return new DatabaseOperation(DatabaseOperation.Type.DELETE, value,
                    "SELECT COUNT(*) AS affected_rows FROM " + delete.group(1) + " WHERE " + where);
        }
        if (CREATE.matcher(value).matches()) {
            return new DatabaseOperation(DatabaseOperation.Type.CREATE, value, "");
        }
        if (ALTER.matcher(value).matches()) {
            return new DatabaseOperation(DatabaseOperation.Type.ALTER, value, "");
        }
        if (DROP.matcher(value).matches()) {
            return new DatabaseOperation(DatabaseOperation.Type.DROP, value, "");
        }
        if (TRUNCATE.matcher(value).matches()) {
            return new DatabaseOperation(DatabaseOperation.Type.TRUNCATE, value, "");
        }
        throw new IllegalArgumentException("仅支持单条 SELECT/WITH、INSERT ... VALUES、带 WHERE 的 UPDATE/DELETE，"
                + "以及 CREATE/ALTER/DROP/TRUNCATE 表结构操作。" );
    }

    private static String normalizeSingleStatement(String sql) {
        if (sql == null || sql.trim().length() == 0) {
            throw new IllegalArgumentException("模型没有生成 SQL。" );
        }
        String value = normalizeModelWrapper(sql.trim());
        if (value.endsWith(";")) {
            value = value.substring(0, value.length() - 1).trim();
        }
        if (value.indexOf(';') >= 0 || value.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("数据库操作只允许单条 SQL，已拒绝多语句或非法字符。" );
        }
        if (value.contains("--") || value.contains("/*") || value.contains("*/")) {
            throw new IllegalArgumentException("数据库操作不允许包含 SQL 注释。" );
        }
        return value;
    }

    private static void validateBoundedWhere(String where, String operationName) {
        String normalized = where.trim().toLowerCase(Locale.ENGLISH)
                .replaceAll("\\s+", " ");
        if (normalized.length() == 0 || normalized.matches("(?:1\\s*=\\s*1|true)")
                || normalized.matches(".*\\bor\\s+(?:1\\s*=\\s*1|true)\\b.*")) {
            throw new IllegalArgumentException(operationName + "操作必须使用有效且有边界的 WHERE 条件。" );
        }
    }

    private static String normalizeModelWrapper(String value) {
        if (value.startsWith("```") && value.endsWith("```")) {
            int firstLineBreak = value.indexOf('\n');
            if (firstLineBreak > 0) {
                value = value.substring(firstLineBreak + 1, value.length() - 3).trim();
            }
        }
        return value;
    }
}
