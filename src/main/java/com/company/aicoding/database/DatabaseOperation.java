package com.company.aicoding.database;

/** A locally validated, single-statement database action. Never trust the model's action label. */
public final class DatabaseOperation {
    public enum Type {
        READ("查询"),
        INSERT("新增"),
        UPDATE("更新"),
        DELETE("删除"),
        CREATE("创建"),
        ALTER("变更结构"),
        DROP("删除对象"),
        TRUNCATE("清空表");

        private final String displayName;

        Type(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private final Type type;
    private final String sql;
    private final String impactPreviewSql;

    DatabaseOperation(Type type, String sql, String impactPreviewSql) {
        this.type = type;
        this.sql = sql;
        this.impactPreviewSql = impactPreviewSql == null ? "" : impactPreviewSql;
    }

    public Type getType() {
        return type;
    }

    public String getSql() {
        return sql;
    }

    public boolean requiresConfirmation() {
        return type != Type.READ;
    }

    public boolean requiresTypedConfirmation() {
        return type == Type.DELETE || type == Type.DROP || type == Type.TRUNCATE
                || (type == Type.ALTER && sql.toLowerCase(java.util.Locale.ENGLISH).matches("(?s).*\\bdrop\\b.*"));
    }

    public String getTypedConfirmationText() {
        if (type == Type.TRUNCATE) {
            return "清空";
        }
        return "删除";
    }

    public boolean isDdl() {
        return type == Type.CREATE || type == Type.ALTER || type == Type.DROP || type == Type.TRUNCATE;
    }

    public String getImpactPreviewSql() {
        return impactPreviewSql;
    }
}
