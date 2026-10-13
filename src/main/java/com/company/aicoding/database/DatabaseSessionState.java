package com.company.aicoding.database;

import com.company.aicoding.session.AgentTraceStep;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Small, durable facts for one database conversation.  Unlike chat text, these
 * fields are written only from the user's request or from local tool results.
 */
public class DatabaseSessionState {
    private static final Pattern TABLE_PATTERN = Pattern.compile(
            "(?i)\\b(?:FROM|JOIN|UPDATE|INTO|TABLE)\\s+([A-Z0-9_$#.]+)");

    private String currentGoal = "";
    private String lastSuccessfulSql = "";
    private String lastResultSummary = "";
    private String lastAssistantConclusion = "";
    private String lastAction = "";
    private boolean aggregateResult;
    private List<String> activeTables = new ArrayList<String>();

    public DatabaseSessionState() {
    }

    public void beginUserGoal(String goal) {
        currentGoal = limit(goal, 600);
    }

    public void recordTrace(List<AgentTraceStep> trace) {
        if (trace == null) return;
        for (AgentTraceStep step : trace) {
            if (step == null) continue;
            String action = safe(step.getAction());
            if (action.length() > 0) lastAction = action;
            if ("databaseSql".equals(action)) {
                if ("未执行".equals(safe(step.getInputSummary()))) {
                    continue;
                }
                String sql = safe(step.getResultSummary());
                if (sql.length() == 0 || "未执行".equals(sql)) {
                    sql = safe(step.getInputSummary());
                }
                if (sql.length() > 0 && !"未执行".equals(sql)) {
                    lastSuccessfulSql = limit(sql, 2400);
                    aggregateResult = isAggregate(sql);
                    addTables(sql);
                }
            } else if ("databaseResult".equals(action)) {
                lastResultSummary = limit(step.getResultSummary(), 1600);
            }
        }
    }

    public void recordAssistantConclusion(String answer) {
        lastAssistantConclusion = limit(answer, 700);
    }

    public boolean isEmpty() {
        return currentGoal.length() == 0 && lastSuccessfulSql.length() == 0
                && activeTables.isEmpty() && lastAssistantConclusion.length() == 0;
    }

    public String toPromptText() {
        StringBuilder builder = new StringBuilder();
        builder.append("{\n");
        builder.append("  \"currentGoal\": \"").append(json(currentGoal)).append("\",\n");
        builder.append("  \"activeTables\": [");
        for (int i = 0; i < activeTables.size(); i++) {
            if (i > 0) builder.append(", ");
            builder.append("\"").append(json(activeTables.get(i))).append("\"");
        }
        builder.append("],\n");
        builder.append("  \"lastSuccessfulSql\": \"").append(json(lastSuccessfulSql)).append("\",\n");
        builder.append("  \"lastResultKind\": \"").append(aggregateResult ? "AGGREGATE" : "DATA_OR_UNKNOWN")
                .append("\",\n");
        builder.append("  \"lastResultSummary\": \"").append(json(lastResultSummary)).append("\",\n");
        builder.append("  \"lastAction\": \"").append(json(lastAction)).append("\",\n");
        builder.append("  \"lastAssistantConclusion\": \"").append(json(lastAssistantConclusion)).append("\"\n");
        builder.append("}");
        return builder.toString();
    }

    private void addTables(String sql) {
        Set<String> tables = new LinkedHashSet<String>(activeTables);
        Matcher matcher = TABLE_PATTERN.matcher(sql);
        while (matcher.find() && tables.size() < 12) {
            String table = matcher.group(1).toUpperCase(Locale.ENGLISH);
            if (!"USER_TABLES".equals(table) && !"ALL_TABLES".equals(table)
                    && !"DBA_TABLES".equals(table) && !"USER_VIEWS".equals(table)) {
                tables.add(table);
            }
        }
        activeTables = new ArrayList<String>(tables);
    }

    private boolean isAggregate(String sql) {
        String value = sql.toUpperCase(Locale.ENGLISH);
        return value.contains("COUNT(") || value.contains("SUM(") || value.contains("AVG(")
                || value.contains("MIN(") || value.contains("MAX(") || value.contains("GROUP BY");
    }

    private static String json(String value) {
        return safe(value).replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", " ").replace("\n", " ");
    }

    private static String limit(String value, int maximum) {
        String clean = safe(value);
        return clean.length() <= maximum ? clean : clean.substring(0, maximum) + "...";
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    public String getCurrentGoal() { return currentGoal; }
    public void setCurrentGoal(String value) { currentGoal = limit(value, 600); }
    public String getLastSuccessfulSql() { return lastSuccessfulSql; }
    public void setLastSuccessfulSql(String value) { lastSuccessfulSql = limit(value, 2400); addTables(lastSuccessfulSql); }
    public String getLastResultSummary() { return lastResultSummary; }
    public void setLastResultSummary(String value) { lastResultSummary = limit(value, 1600); }
    public String getLastAssistantConclusion() { return lastAssistantConclusion; }
    public void setLastAssistantConclusion(String value) { lastAssistantConclusion = limit(value, 700); }
    public String getLastAction() { return lastAction; }
    public void setLastAction(String value) { lastAction = limit(value, 120); }
    public boolean isAggregateResult() { return aggregateResult; }
    public void setAggregateResult(boolean value) { aggregateResult = value; }
    public List<String> getActiveTables() { return new ArrayList<String>(activeTables); }
    public void setActiveTables(List<String> values) {
        activeTables = values == null ? new ArrayList<String>() : new ArrayList<String>(values);
    }
}
