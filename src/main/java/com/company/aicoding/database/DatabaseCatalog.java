package com.company.aicoding.database;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Lightweight database inventory. It intentionally contains table names but no column metadata. */
public final class DatabaseCatalog {
    private final String catalogName;
    private final String schemaName;
    private final List<String> tableNames;
    private final boolean truncated;

    public DatabaseCatalog(String catalogName, String schemaName, List<String> tableNames, boolean truncated) {
        this.catalogName = catalogName;
        this.schemaName = schemaName;
        this.tableNames = tableNames == null
                ? new ArrayList<String>() : new ArrayList<String>(tableNames);
        this.truncated = truncated;
    }

    public String getCatalogName() {
        return catalogName;
    }

    public String getSchemaName() {
        return schemaName;
    }

    public List<String> getTableNames() {
        return Collections.unmodifiableList(tableNames);
    }

    public int getTableCount() {
        return tableNames.size();
    }

    public boolean isTruncated() {
        return truncated;
    }

    /**
     * Builds a compact model-facing index. The complete inventory remains local; the model only
     * receives as many names as fit the explicit context budget.
     */
    public String toModelIndex(int maxChars) {
        int budget = Math.max(1000, maxChars);
        StringBuilder builder = new StringBuilder();
        builder.append("可见表/视图总数：").append(tableNames.size()).append('\n');
        builder.append("候选名称：\n");
        int included = 0;
        for (String name : tableNames) {
            String next = (included == 0 ? "" : ", ") + name;
            if (builder.length() + next.length() > budget) {
                break;
            }
            builder.append(next);
            included++;
        }
        if (included < tableNames.size()) {
            builder.append("\n[为控制模型上下文，本次发送 ").append(included).append("/")
                    .append(tableNames.size()).append(" 个名称；完整索引仅保留在本地。]");
        }
        return builder.toString();
    }

    public List<String> validateSelectedTables(List<String> requested, int maximum) {
        Set<String> allowed = new LinkedHashSet<String>();
        for (String name : tableNames) {
            allowed.add(name.toUpperCase(Locale.ENGLISH));
        }
        List<String> result = new ArrayList<String>();
        Set<String> seen = new LinkedHashSet<String>();
        if (requested != null) {
            for (String value : requested) {
                String clean = value == null ? "" : value.trim();
                String key = clean.toUpperCase(Locale.ENGLISH);
                if (clean.length() > 0 && allowed.contains(key) && seen.add(key)) {
                    result.add(findOriginal(key));
                    if (result.size() >= maximum) {
                        break;
                    }
                }
            }
        }
        return result;
    }

    /** Local fallback for broad business concepts when the model cannot map Chinese wording to English table names. */
    public List<String> findLikelyTables(String question, int maximum) {
        String normalized = question == null ? "" : question.toLowerCase(Locale.ENGLISH);
        List<String> hints = new ArrayList<String>();
        if (normalized.contains("人员") || normalized.contains("人事") || normalized.contains("员工")
                || normalized.contains("职工") || normalized.contains("用户")) {
            Collections.addAll(hints, "person", "worker", "user", "employee", "staff", "people", "human");
        }
        if (normalized.contains("部门") || normalized.contains("组织")) {
            Collections.addAll(hints, "dept", "department", "org", "group");
        }
        if (normalized.contains("考勤") || normalized.contains("打卡")) {
            Collections.addAll(hints, "clock", "attendance", "sign", "askwork");
        }
        if (normalized.contains("订单")) {
            Collections.addAll(hints, "order", "booking");
        }
        if (normalized.contains("车辆") || normalized.contains("用车")) {
            Collections.addAll(hints, "car", "vehicle", "driver");
        }
        List<String> result = new ArrayList<String>();
        Set<String> seen = new LinkedHashSet<String>();
        for (String name : tableNames) {
            String lower = name.toLowerCase(Locale.ENGLISH);
            for (String hint : hints) {
                if (lower.contains(hint) && seen.add(lower)) {
                    result.add(name);
                    break;
                }
            }
            if (result.size() >= maximum) {
                break;
            }
        }
        return result;
    }

    public List<String> searchTableNames(String query, int maximum) {
        String clean = query == null ? "" : query.trim();
        if (clean.length() == 0) {
            return new ArrayList<String>(tableNames.subList(0, Math.min(maximum, tableNames.size())));
        }
        LinkedHashSet<String> result = new LinkedHashSet<String>();
        String[] terms = clean.toLowerCase(Locale.ENGLISH).split("[\\s,，、/]+");
        for (String name : tableNames) {
            String lower = name.toLowerCase(Locale.ENGLISH);
            for (String term : terms) {
                if (term.length() > 0 && lower.contains(term)) {
                    result.add(name);
                    break;
                }
            }
            if (result.size() >= maximum) {
                break;
            }
        }
        if (result.isEmpty()) {
            result.addAll(findLikelyTables(clean, maximum));
        }
        return new ArrayList<String>(result);
    }

    private String findOriginal(String upperCaseName) {
        for (String name : tableNames) {
            if (name.toUpperCase(Locale.ENGLISH).equals(upperCaseName)) {
                return name;
            }
        }
        return upperCaseName;
    }
}
