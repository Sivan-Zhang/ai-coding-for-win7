package com.company.aicoding.database;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class DatabaseSchema {
    private final List<TableSchema> tables = new ArrayList<TableSchema>();

    public void addTable(TableSchema table) {
        if (table != null) {
            tables.add(table);
        }
    }

    public int getTableCount() {
        return tables.size();
    }

    public List<TableSchema> getTables() {
        return Collections.unmodifiableList(tables);
    }

    public String toPromptText() {
        if (tables.isEmpty()) {
            return "[数据库结构为空或当前账号没有可见表。]";
        }
        StringBuilder builder = new StringBuilder();
        for (TableSchema table : tables) {
            builder.append("TABLE ").append(table.getName()).append(": ");
            for (int i = 0; i < table.getColumns().size(); i++) {
                if (i > 0) {
                    builder.append(", ");
                }
                ColumnSchema column = table.getColumns().get(i);
                builder.append(column.getName()).append(" (").append(column.getType()).append(")");
            }
            builder.append('\n');
        }
        return builder.toString();
    }

    public String toPromptTextForQuestion(String question) {
        if (tables.isEmpty()) {
            return toPromptText();
        }
        String normalizedQuestion = question == null ? "" : question.toLowerCase(Locale.ENGLISH);
        List<TableSchema> mentionedTables = new ArrayList<TableSchema>();
        for (TableSchema table : tables) {
            String tableName = table.getName().toLowerCase(Locale.ENGLISH);
            if (tableName.length() > 0 && normalizedQuestion.contains(tableName)) {
                mentionedTables.add(table);
            }
        }
        if (mentionedTables.isEmpty()) {
            return toPromptText();
        }
        StringBuilder builder = new StringBuilder();
        builder.append("用户问题明确提到了以下表，只优先在这些表中查询：\n");
        appendPromptTables(builder, mentionedTables);
        return builder.toString();
    }

    private void appendPromptTables(StringBuilder builder, List<TableSchema> selectedTables) {
        for (TableSchema table : selectedTables) {
            builder.append("TABLE ").append(table.getName()).append(": ");
            for (int i = 0; i < table.getColumns().size(); i++) {
                if (i > 0) {
                    builder.append(", ");
                }
                ColumnSchema column = table.getColumns().get(i);
                builder.append(column.getName()).append(" (").append(column.getType()).append(")");
            }
            builder.append('\n');
        }
    }

    public static class TableSchema {
        private final String name;
        private final List<ColumnSchema> columns = new ArrayList<ColumnSchema>();

        public TableSchema(String name) {
            this.name = name == null ? "" : name;
        }

        public String getName() {
            return name;
        }

        public void addColumn(String name, String type) {
            columns.add(new ColumnSchema(name, type));
        }

        public List<ColumnSchema> getColumns() {
            return Collections.unmodifiableList(columns);
        }
    }

    public static class ColumnSchema {
        private final String name;
        private final String type;

        public ColumnSchema(String name, String type) {
            this.name = name == null ? "" : name;
            this.type = type == null ? "" : type;
        }

        public String getName() {
            return name;
        }

        public String getType() {
            return type;
        }
    }
}
