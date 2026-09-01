package com.company.aicoding.database;

import java.util.ArrayList;
import java.util.List;

public class DatabaseSqlPlan {
    public static final String ACTION_SQL = "sql";
    public static final String ACTION_REPLY = "reply";
    public static final String ACTION_TEST_CONNECTION = "test_connection";
    public static final String ACTION_DESCRIBE_SCHEMA = "describe_schema";
    public static final String ACTION_FIND_TABLES = "find_tables";

    private String action = "";
    private String sql = "";
    private String reason = "";
    private String response = "";
    private List<String> tables = new ArrayList<String>();

    public DatabaseSqlPlan() {
    }

    public DatabaseSqlPlan(String sql, String reason) {
        this.action = sql == null || sql.trim().length() == 0 ? ACTION_REPLY : ACTION_SQL;
        this.sql = sql == null ? "" : sql;
        this.reason = reason == null ? "" : reason;
    }

    public String getAction() {
        if (action == null || action.trim().length() == 0) {
            return sql == null || sql.trim().length() == 0 ? ACTION_REPLY : ACTION_SQL;
        }
        return action.trim().toLowerCase(java.util.Locale.ENGLISH);
    }

    public void setAction(String action) {
        this.action = action == null ? "" : action;
    }

    public String getSql() {
        return sql;
    }

    public void setSql(String sql) {
        this.sql = sql == null ? "" : sql;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason == null ? "" : reason;
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response == null ? "" : response;
    }

    public List<String> getTables() {
        return tables == null ? new ArrayList<String>() : new ArrayList<String>(tables);
    }

    public void setTables(List<String> tables) {
        this.tables = tables == null ? new ArrayList<String>() : new ArrayList<String>(tables);
    }
}
