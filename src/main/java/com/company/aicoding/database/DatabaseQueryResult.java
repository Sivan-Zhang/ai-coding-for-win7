package com.company.aicoding.database;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class DatabaseQueryResult {
    private final List<String> columns;
    private final List<List<String>> rows;
    private final boolean truncated;
    private final long elapsedMillis;

    public DatabaseQueryResult(List<String> columns, List<List<String>> rows,
                               boolean truncated, long elapsedMillis) {
        this.columns = new ArrayList<String>(columns == null ? Collections.<String>emptyList() : columns);
        this.rows = new ArrayList<List<String>>();
        if (rows != null) {
            for (List<String> row : rows) {
                this.rows.add(new ArrayList<String>(row == null ? Collections.<String>emptyList() : row));
            }
        }
        this.truncated = truncated;
        this.elapsedMillis = elapsedMillis;
    }

    public List<String> getColumns() {
        return Collections.unmodifiableList(columns);
    }

    public List<List<String>> getRows() {
        List<List<String>> copy = new ArrayList<List<String>>();
        for (List<String> row : rows) {
            copy.add(Collections.unmodifiableList(row));
        }
        return Collections.unmodifiableList(copy);
    }

    public int getRowCount() {
        return rows.size();
    }

    public boolean isTruncated() {
        return truncated;
    }

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    public String toDisplayText() {
        StringBuilder builder = new StringBuilder();
        builder.append("查询耗时：").append(elapsedMillis).append(" ms\n");
        builder.append("结果行数：").append(rows.size());
        if (truncated) {
            builder.append("（仅为界面预览，已达到安全返回上限；使用“保存到...”可原样导出完整查询结果）");
        }
        builder.append('\n');
        if (rows.isEmpty()) {
            builder.append("未找到符合条件的数据。\n");
            return builder.toString();
        }
        builder.append("列：").append(columns).append('\n');
        for (int i = 0; i < rows.size(); i++) {
            builder.append("第 ").append(i + 1).append(" 行：");
            List<String> row = rows.get(i);
            for (int j = 0; j < row.size(); j++) {
                if (j > 0) {
                    builder.append(" | ");
                }
                String column = j < columns.size() ? columns.get(j) : "column" + (j + 1);
                builder.append(column).append('=').append(row.get(j));
            }
            builder.append('\n');
        }
        return builder.toString();
    }
}
