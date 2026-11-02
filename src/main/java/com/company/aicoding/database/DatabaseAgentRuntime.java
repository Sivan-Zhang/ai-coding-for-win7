package com.company.aicoding.database;

import com.company.aicoding.agent.AgentAction;
import com.company.aicoding.ai.OpenAiCompatibleClient;
import com.company.aicoding.config.AppConfig;
import com.company.aicoding.context.ContextBudgeter;
import com.company.aicoding.session.AgentTraceStep;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Database capability profile for the same observe/tool/decide loop used by coding mode. */
public final class DatabaseAgentRuntime {
    public interface Listener {
        void onProgress(String message);
    }

    public static final class Result {
        private final String answer;
        private final DatabaseOperation plannedWrite;
        private final int estimatedRows;
        private final String lastSql;
        private final String lastRawResult;
        private final List<File> artifacts;
        private final List<String> steps;
        private final List<AgentTraceStep> trace;

        private Result(String answer, DatabaseOperation plannedWrite, int estimatedRows,
                       String lastSql, String lastRawResult, List<File> artifacts,
                       List<String> steps, List<AgentTraceStep> trace) {
            this.answer = answer == null ? "" : answer;
            this.plannedWrite = plannedWrite;
            this.estimatedRows = estimatedRows;
            this.lastSql = lastSql == null ? "" : lastSql;
            this.lastRawResult = lastRawResult == null ? "" : lastRawResult;
            this.artifacts = artifacts;
            this.steps = steps;
            this.trace = trace;
        }

        public String getAnswer() { return answer; }
        public DatabaseOperation getPlannedWrite() { return plannedWrite; }
        public int getEstimatedRows() { return estimatedRows; }
        public String getLastSql() { return lastSql; }
        public String getLastRawResult() { return lastRawResult; }
        public List<File> getArtifacts() { return artifacts; }
        public List<String> getSteps() { return steps; }
        public List<AgentTraceStep> getTrace() { return trace; }
    }

    private final AppConfig config;
    private final OpenAiCompatibleClient client;
    private final DatabaseQueryService database;
    private final File artifactDirectory;

    public DatabaseAgentRuntime(AppConfig config, OpenAiCompatibleClient client, File artifactDirectory) {
        this.config = config;
        this.client = client;
        this.database = new DatabaseQueryService(config);
        this.artifactDirectory = artifactDirectory;
    }

    public Result run(String requirement, String conversationContext, Listener listener) throws Exception {
        List<String> steps = new ArrayList<String>();
        List<AgentTraceStep> trace = new ArrayList<AgentTraceStep>();
        List<File> artifacts = new ArrayList<File>();
        StringBuilder observations = new StringBuilder();
        Set<String> executed = new LinkedHashSet<String>();
        DatabaseCatalog catalog = null;
        DatabaseQueryResult lastResult = null;
        String lastSql = "";
        String lastRaw = "";
        boolean databaseObserved = false;
        int maxTurns = Math.max(4, config.getAgentMaxTurns());
        OpenAiCompatibleClient.AgentSession session = client.startDatabaseAgentSession(requirement, conversationContext);

        // Exporting a previously discussed table is a deterministic local operation, not a task
        // that should be re-inferred from a long natural-language history.  In particular, a
        // preceding COUNT(*) must never be exported instead of the table's records.
        if (isExportRequest(requirement)) {
            Result focusedExport = exportFocusedConversationData(requirement, conversationContext,
                    artifacts, steps, trace, listener);
            if (focusedExport != null) {
                return focusedExport;
            }
        }

        for (int turn = 1; turn <= maxTurns; turn++) {
            if (Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException("任务已中断");
            progress(listener, "数据库 Agent 第 " + turn + " 轮：正在规划下一步...");
            long modelStarted=System.nanoTime();
            AgentAction action = client.decideDatabaseAgentAction(session, requirement, conversationContext,
                    ContextBudgeter.fitAgentObservations(observations.toString(), config.getMaxContextChars()));
            addStep(steps,trace,turn,"modelTiming","模型返回耗时 "+((System.nanoTime()-modelStarted)/1000000)+" 毫秒；"+client.getLastContextStatus());
            if (action == null || action.getAction() == null) {
                throw new IOException("数据库 Agent 没有返回有效动作。");
            }
            String actionName = action.getAction().trim();
            if ("finish".equals(actionName)) {
                if (requiresDatabaseEvidence(requirement) && !databaseObserved) {
                    appendObservation(observations, turn, "finishRejected",
                            "问题涉及数据库事实，但尚未调用数据库工具。请先观察真实连接、表、字段或查询结果。 ");
                    addStep(steps, trace, turn, "databaseFinishRejected", "缺少数据库证据");
                    continue;
                }
                String answer = action.getMessage() == null ? "" : action.getMessage().trim();
                if (answer.length() == 0) {
                    appendObservation(observations, turn, "finishRejected", "最终回答不能为空。");
                    continue;
                }
                addStep(steps, trace, turn, "databaseFinish", "已根据真实工具结果回答");
                return result(answer, null, -1, lastSql, lastRaw, artifacts, steps, trace);
            }

            String key = actionName + "|" + safe(action.getQuery()) + "|" + action.getPaths();
            if (executed.contains(key) && !"createArtifact".equals(actionName)) {
                appendObservation(observations, turn, actionName, "相同工具调用已经执行，请换一种观察或直接回答。");
                addStep(steps, trace, turn, "databaseDuplicateSkipped", key);
                client.recordAgentToolResult(session, action, "相同工具调用已经执行，请换一种观察或直接回答。");
                continue;
            }

            progress(listener, displayAction(actionName));
            boolean completedAction = false;
            int observationStart = observations.length();
            try {
                if ("testConnection".equals(actionName)) {
                    String product = database.testConnection();
                    databaseObserved = true;
                    appendObservation(observations, turn, actionName, "连接成功：" + product);
                    addStep(steps, trace, turn, "databaseConnection", product);
                    completedAction = true;
                } else if ("listTables".equals(actionName)) {
                    if (catalog == null) catalog = database.readCatalog();
                    List<String> names = catalog.searchTableNames(action.getQuery(), 120);
                    databaseObserved = true;
                    String response = "当前账号共可见 " + catalog.getTableCount() + " 张表或视图；本次返回 "
                            + names.size() + " 个匹配名称：\n" + join(names);
                    appendObservation(observations, turn, actionName, response);
                    addStep(steps, trace, turn, "databaseCatalogLocal", response);
                    completedAction = true;
                } else if ("describeTables".equals(actionName)) {
                    if (catalog == null) catalog = database.readCatalog();
                    List<String> selected = catalog.validateSelectedTables(action.getPaths(), 12);
                    DatabaseSchema schema = database.readSchema(catalog, selected);
                    databaseObserved = true;
                    String response = schema.toPromptText();
                    appendObservation(observations, turn, actionName, response);
                    addStep(steps, trace, turn, "databaseColumnsLocal", response);
                    completedAction = true;
                } else if ("executeQuery".equals(actionName)) {
                    lastSql = SqlSafetyValidator.validateReadOnly(action.getQuery());
                    lastResult = database.executeReadOnly(lastSql);
                    lastRaw = lastResult.toDisplayText();
                    databaseObserved = true;
                    appendObservation(observations, turn, actionName,
                            "实际执行 SQL：\n" + lastSql + "\n查询摘要（完整结果仅保留在本地预览，不发送给模型）：\n"
                                    + queryObservation(lastResult));
                    trace.add(new AgentTraceStep(turn, "databaseSql", "", lastSql));
                    trace.add(new AgentTraceStep(turn, "databaseResult", "", lastRaw));
                    steps.add("第" + turn + "轮：执行只读 SQL，返回 " + lastResult.getRowCount() + " 行");
                    completedAction = true;
                } else if ("prepareWrite".equals(actionName)) {
                    DatabaseOperation operation = SqlSafetyValidator.validateOperation(action.getQuery());
                    if (!operation.requiresConfirmation()) {
                        appendObservation(observations, turn, actionName,
                                "这是只读 SQL，请使用 executeQuery，而不是 prepareWrite。");
                        client.recordAgentToolResult(session, action,
                                "这是只读 SQL，请使用 executeQuery，而不是 prepareWrite。");
                        continue;
                    }
                    int estimated = database.estimateAffectedRows(operation);
                    trace.add(new AgentTraceStep(turn, "databaseSql", "未执行", operation.getSql()));
                    trace.add(new AgentTraceStep(turn, "databaseWritePreview", String.valueOf(estimated),
                            "已生成方案，等待用户确认"));
                    steps.add("第" + turn + "轮：生成数据库写入预览，等待人工确认");
                    completedAction = true;
                    return result("", operation, estimated, operation.getSql(), lastRaw,
                            artifacts, steps, trace);
                } else if ("createArtifact".equals(actionName)) {
                    File file = createArtifact(firstPath(action), action.getMessage());
                    artifacts.add(file);
                    appendObservation(observations, turn, actionName, "已生成文件：" + file.getAbsolutePath());
                    addStep(steps, trace, turn, "databaseArtifact", file.getName());
                    completedAction = true;
                } else if ("exportResult".equals(actionName)) {
                    if (lastResult == null) {
                        appendObservation(observations, turn, actionName, "还没有查询结果，请先 executeQuery。");
                        client.recordAgentToolResult(session, action, "还没有查询结果，请先 executeQuery。");
                        continue;
                    }
                    ExportedArtifact exported = exportResult(firstPath(action), lastSql);
                    artifacts.add(exported.file);
                    appendObservation(observations, turn, actionName,
                            "已原样导出完整查询结果，共 " + exported.stats.getRowCount() + " 行，文件："
                                    + exported.file.getName() + "。导出数据内容没有发送给模型。");
                    addStep(steps, trace, turn, "databaseArtifact", exported.file.getName());
                    completedAction = true;
                } else {
                    appendObservation(observations, turn, actionName, "未知数据库工具，请从允许的 action 中重新选择。");
                }
                if (completedAction && !"createArtifact".equals(actionName)) {
                    executed.add(key);
                }
                if (completedAction) {
                    client.recordAgentToolResult(session, action, observations.substring(observationStart));
                } else {
                    client.recordAgentToolResult(session, action, observations.substring(observationStart));
                }
            } catch (Exception ex) {
                String error = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                appendObservation(observations, turn, actionName, "工具执行失败：" + error);
                trace.add(new AgentTraceStep(turn, "databaseToolFailed", actionName, error));
                steps.add("第" + turn + "轮：" + actionName + " 失败：" + error);
                client.recordAgentToolResult(session, action, observations.substring(observationStart));
            }
        }
        String answer = client.summarizeAgentObservations(requirement, conversationContext,
                ContextBudgeter.fitAgentObservations(observations.toString(), config.getMaxContextChars()));
        return result("已达到本次工具轮次上限（" + maxTurns + "轮），以下为当前进展，任务可能尚未完成。\n\n" + answer,
                null, -1, lastSql, lastRaw, artifacts, steps, trace);
    }

    private Result exportFocusedConversationData(String requirement, String conversationContext,
                                                  List<File> artifacts, List<String> steps,
                                                  List<AgentTraceStep> trace, Listener listener) throws Exception {
        String focusTable = contextValue(conversationContext, "FOCUS_TABLE");
        if (!isSafeTableIdentifier(focusTable)) {
            return null;
        }
        DatabaseCatalog catalog = database.readCatalog();
        List<String> selected = catalog.validateSelectedTables(
                java.util.Collections.singletonList(focusTable), 1);
        if (selected.isEmpty()) {
            return null;
        }
        String table = selected.get(0);
        progress(listener, "正在读取并保存 " + table + " 的完整数据...");
        String sql = "SELECT * FROM " + table;
        DatabaseQueryResult preview = database.executeReadOnly(sql);
        ExportedArtifact exported = exportResult(table.toLowerCase(java.util.Locale.ENGLISH) + "-data.csv", sql);
        String raw = preview.toDisplayText();
        trace.add(new AgentTraceStep(1, "databaseSql", "导出前读取表明细", sql));
        trace.add(new AgentTraceStep(1, "databaseResult", "本地预览", raw));
        trace.add(new AgentTraceStep(2, "databaseArtifact", "完整导出",
                exported.file.getName() + "，共 " + exported.stats.getRowCount() + " 行"));
        steps.add("第1轮：读取 " + table + " 的数据预览（" + preview.getRowCount() + " 行）");
        steps.add("第2轮：完整导出 " + table + "（" + exported.stats.getRowCount() + " 行）");
        artifacts.add(exported.file);
        String answer = "已按当前对话中的数据对象导出 “" + table + "” 的完整数据，共 "
                + exported.stats.getRowCount() + " 行。\n文件：" + exported.file.getName()
                + "\n可在结果区点击“保存到...”选择目标目录，或点击“打开所在目录”。";
        return result(answer, null, -1, sql, raw, artifacts, steps, trace);
    }

    private boolean isExportRequest(String requirement) {
        String value = safe(requirement).toLowerCase(java.util.Locale.ENGLISH);
        return value.contains("导出") || value.contains("保存") || value.contains("下载")
                || value.contains("表格") || value.contains("excel") || value.contains("csv");
    }

    private String contextValue(String context, String name) {
        if (context == null || name == null) {
            return "";
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(?m)^"
                + java.util.regex.Pattern.quote(name) + "=([^\\r\\n]*)").matcher(context);
        return matcher.find() ? matcher.group(1).trim() : "";
    }

    private boolean isSafeTableIdentifier(String table) {
        return table != null && table.matches("[A-Za-z][A-Za-z0-9_$#]*");
    }

    private Result result(String answer, DatabaseOperation operation, int estimatedRows, String sql,
                          String raw, List<File> artifacts, List<String> steps, List<AgentTraceStep> trace) {
        return new Result(answer, operation, estimatedRows, sql, raw,
                new ArrayList<File>(artifacts), steps, trace);
    }

    private void addStep(List<String> steps, List<AgentTraceStep> trace, int turn, String action, String detail) {
        steps.add("第" + turn + "轮：" + action + "：" + detail);
        trace.add(new AgentTraceStep(turn, action, "", detail));
    }

    private void appendObservation(StringBuilder observations, int turn, String action, String content) {
        observations.append("\n--- turn ").append(turn).append(" action=").append(action)
                .append(" ---\n").append(limit(content, 16000));
    }

    private File createArtifact(String requestedName, String content) throws IOException {
        String name = safeFileName(requestedName, "database-report.md");
        ensureArtifactDirectory();
        File file = new File(artifactDirectory, name).getCanonicalFile();
        if (!file.getPath().startsWith(artifactDirectory.getCanonicalPath() + File.separator)) {
            throw new IOException("导出文件名不安全。");
        }
        Files.write(file.toPath(), safe(content).getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private ExportedArtifact exportResult(String requestedName, String sql) throws IOException, java.sql.SQLException {
        if (sql == null || sql.trim().length() == 0) {
            throw new IOException("还没有可导出的只读 SQL。请先执行查询。");
        }
        String name = safeFileName(requestedName, "database-result.csv");
        if (!name.toLowerCase(java.util.Locale.ENGLISH).endsWith(".csv")) {
            int dot = name.lastIndexOf('.');
            name = (dot > 0 ? name.substring(0, dot) : name) + ".csv";
        }
        ensureArtifactDirectory();
        File file = new File(artifactDirectory, name).getCanonicalFile();
        if (!file.getPath().startsWith(artifactDirectory.getCanonicalPath() + File.separator)) {
            throw new IOException("导出文件名不安全。");
        }
        return new ExportedArtifact(file, database.exportReadOnlyToCsv(sql, file));
    }

    private String queryObservation(DatabaseQueryResult result) {
        StringBuilder summary = new StringBuilder();
        summary.append("预览返回 ").append(result.getRowCount()).append(" 行，耗时 ")
                .append(result.getElapsedMillis()).append(" ms");
        if (result.isTruncated()) {
            summary.append("；预览已到上限，完整结果可通过 exportResult 原样导出。");
        }
        summary.append("\n列：").append(result.getColumns()).append("\n样例（最多 5 行）：\n");
        int maxRows = Math.min(5, result.getRows().size());
        for (int i = 0; i < maxRows; i++) {
            List<String> row = result.getRows().get(i);
            summary.append("第 ").append(i + 1).append(" 行：");
            for (int j = 0; j < row.size(); j++) {
                if (j > 0) summary.append(" | ");
                String column = j < result.getColumns().size() ? result.getColumns().get(j) : "列" + (j + 1);
                summary.append(column).append('=').append(limit(row.get(j), 240));
            }
            summary.append('\n');
        }
        return limit(summary.toString(), 4000);
    }

    private static final class ExportedArtifact {
        private final File file;
        private final DatabaseQueryService.ExportStats stats;

        private ExportedArtifact(File file, DatabaseQueryService.ExportStats stats) {
            this.file = file;
            this.stats = stats;
        }
    }

    private void ensureArtifactDirectory() throws IOException {
        if (!artifactDirectory.isDirectory() && !artifactDirectory.mkdirs()) {
            throw new IOException("无法创建数据库文件工作区：" + artifactDirectory.getAbsolutePath());
        }
    }

    private String safeFileName(String requested, String fallback) {
        String name = requested == null ? "" : new File(requested.trim()).getName();
        if (name.length() == 0) name = fallback;
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private String firstPath(AgentAction action) {
        return action.getPaths().isEmpty() ? "" : action.getPaths().get(0);
    }

    private boolean requiresDatabaseEvidence(String requirement) {
        String value = requirement == null ? "" : requirement;
        return value.contains("数据库") || value.contains("表") || value.contains("字段") || value.contains("数据")
                || value.toLowerCase(java.util.Locale.ENGLISH).contains("sql");
    }

    private String displayAction(String action) {
        if ("testConnection".equals(action)) return "正在测试数据库连接...";
        if ("listTables".equals(action)) return "正在浏览数据库对象...";
        if ("describeTables".equals(action)) return "正在按需读取表字段...";
        if ("executeQuery".equals(action)) return "正在执行只读查询...";
        if ("prepareWrite".equals(action)) return "正在生成待确认的数据库操作...";
        if ("createArtifact".equals(action) || "exportResult".equals(action)) return "正在生成导出文件...";
        return "数据库 Agent 正在处理...";
    }

    private void progress(Listener listener, String message) {
        if (listener != null) listener.onProgress(message);
    }

    private String limit(String value, int maximum) {
        String clean = value == null ? "" : value;
        return clean.length() <= maximum ? clean : clean.substring(0, maximum)
                + "\n[仅本轮工具观察摘要已裁剪；不代表模型上下文溢出]";
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String join(List<String> values) {
        StringBuilder builder = new StringBuilder();
        for (String value : values) {
            if (builder.length() > 0) builder.append("、");
            builder.append(value);
        }
        return builder.toString();
    }
}
