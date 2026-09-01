package com.company.aicoding.agent;

import com.company.aicoding.ai.OpenAiCompatibleClient;
import com.company.aicoding.config.AppConfig;
import com.company.aicoding.context.ContextBudgeter;
import com.company.aicoding.model.AiChangeResponse;
import com.company.aicoding.model.SelectedFile;
import com.company.aicoding.session.AgentTraceStep;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Owns the model/tool loop for Agent mode. UI code only supplies side effects. */
public final class AgentRuntime {
    public interface Listener {
        void onProgress(String message);
        void onDelta(String delta);
    }

    public interface ToolExecutor {
        String execute(AgentAction action) throws Exception;
    }

    public interface FileReader {
        List<SelectedFile> read(List<String> paths, boolean allowMissing) throws IOException;
    }

    public interface ChangeGenerator {
        ChangeResult generate(String requirement, List<SelectedFile> files, String context,
                              List<String> steps, List<AgentTraceStep> trace, Listener listener) throws Exception;
    }

    public static final class ChangeResult {
        private final AiChangeResponse response;
        private final List<SelectedFile> files;

        public ChangeResult(AiChangeResponse response, List<SelectedFile> files) {
            this.response = response;
            this.files = files == null ? new ArrayList<SelectedFile>() : files;
        }

        public AiChangeResponse getResponse() {
            return response;
        }

        public List<SelectedFile> getFiles() {
            return files;
        }
    }

    public static final class Result {
        private final String answer;
        private final ChangeResult changes;
        private final List<String> steps;
        private final List<AgentTraceStep> trace;

        private Result(String answer, ChangeResult changes, List<String> steps, List<AgentTraceStep> trace) {
            this.answer = answer;
            this.changes = changes;
            this.steps = steps;
            this.trace = trace;
        }

        public boolean hasChanges() {
            return changes != null && changes.getResponse() != null;
        }

        public String getAnswer() {
            return answer;
        }

        public ChangeResult getChanges() {
            return changes;
        }

        public List<String> getSteps() {
            return steps;
        }

        public List<AgentTraceStep> getTrace() {
            return trace;
        }
    }

    private final AppConfig config;
    private final OpenAiCompatibleClient client;
    private final AgentToolRegistry toolRegistry;
    private final File projectRoot;
    private final ToolExecutor toolExecutor;
    private final FileReader fileReader;
    private final ChangeGenerator changeGenerator;

    public AgentRuntime(AppConfig config, OpenAiCompatibleClient client, AgentToolRegistry toolRegistry,
                        File projectRoot, ToolExecutor toolExecutor, FileReader fileReader,
                        ChangeGenerator changeGenerator) {
        this.config = config;
        this.client = client;
        this.toolRegistry = toolRegistry;
        this.projectRoot = projectRoot;
        this.toolExecutor = toolExecutor;
        this.fileReader = fileReader;
        this.changeGenerator = changeGenerator;
    }

    public Result run(String requirement, String conversationContext, String intentName,
                      List<String> selectedPathHints, Listener listener) throws Exception {
        final List<String> steps = new ArrayList<String>();
        final List<AgentTraceStep> trace = new ArrayList<AgentTraceStep>();
        final StringBuilder observations = new StringBuilder();
        observations.append("Intent: ").append(intentName).append('\n');
        List<String> hints = selectedPathHints == null ? new ArrayList<String>() : selectedPathHints;
        String agentRequirement = requirement;
        boolean standaloneCreation = isStandaloneCreationRequest(requirement);
        if (standaloneCreation) {
            agentRequirement += "\n\n这是一个独立的新建任务，不是在修改现有项目。"
                    + "除非用户明确要求参考现有文件，否则不要先扫描、搜索或读取项目目录；"
                    + "请直接调用 createFiles 创建最合适的新文件，然后交给客户端生成预览。";
            addStep(steps, trace, 0, "standaloneCreation", "独立新建任务，跳过无关项目扫描");
            List<String> directPaths = inferStandaloneCreationPaths(requirement);
            if (!directPaths.isEmpty()) {
                progress(listener, "已确定新文件 " + directPaths + "，正在生成内容...");
                List<SelectedFile> files = fileReader.read(directPaths, true);
                addStep(steps, trace, 0, "directCreate", "直接创建 " + directPaths + "，不扫描项目目录");
                ChangeResult generated = changeGenerator.generate(requirement, files,
                        conversationContext, steps, trace, listener);
                return new Result(null, generated, steps, trace);
            }
        }
        if (!hints.isEmpty()) {
            observations.append("User-selected candidate files: ").append(hints).append('\n');
            agentRequirement += "\n\nUser-selected candidate files: " + hints
                    + ". These are path hints only; their contents have not been uploaded. "
                    + "Decide whether reading any is useful for the request. Do not read every selected file by default. "
                    + "Prefer these paths before searching the whole project unless they are insufficient.";
            addStep(steps, trace, 0, "selectedCandidates", hints.toString());
        }
        OpenAiCompatibleClient.AgentSession session = client.startAgentSession(agentRequirement, conversationContext);
        AutoModifyTargetResolver targetResolver = new AutoModifyTargetResolver();
        Set<String> observedModifyPaths = new LinkedHashSet<String>();
        Set<String> executedActionKeys = new LinkedHashSet<String>();
        boolean commandAttempted = false;
        boolean hasProjectEvidence = false;
        boolean needsProjectEvidence = !"execute".equals(intentName) && requiresProjectEvidence(requirement);
        int maxTurns = "execute".equals(intentName)
                ? Math.max(config.getAgentMaxTurns(), 12) : config.getAgentMaxTurns();

        for (int turn = 1; turn <= maxTurns; turn++) {
            progress(listener, "正在规划下一步...");
            AgentAction action = client.decideAgentAction(session, agentRequirement, conversationContext,
                    observations.toString() + "\n\n可用工具：\n" + toolRegistry.describeForPrompt());
            String actionName = action == null || action.getAction() == null ? "" : action.getAction().trim();
            String decisionSource = action != null && action.isNativeToolCall() ? "原生工具调用" : "JSON 兼容调用";

            if ("finish".equals(actionName)) {
                if (needsProjectEvidence && !hasProjectEvidence) {
                    String feedback = "用户的问题需要依据当前项目作答，但尚未读取、搜索或查看任何项目内容。"
                            + "请先选择最小且相关的项目工具，再根据实际结果回答；不要凭目录名或猜测作答。";
                    client.recordAgentFeedback(session, feedback);
                    addStep(steps, trace, turn, "finishRejectedNoEvidence", feedback);
                    continue;
                }
                if ("execute".equals(intentName) && !commandAttempted) {
                    String feedback = "执行任务必须先调用 runCommand 或 startCommand，不能只返回普通回答。";
                    client.recordAgentFeedback(session, feedback);
                    addStep(steps, trace, turn, "finishRejectedNoCommand", feedback);
                    continue;
                }
                if ("modify".equals(intentName)) {
                    if (!observedModifyPaths.isEmpty()) {
                        return changes(requirement, conversationContext, observedModifyPaths, turn,
                                "finishConvertedToModify", observations, steps, trace, listener);
                    }
                    String feedback = "这是修改任务，必须定位文件并调用 modifyFiles/createFiles，不能用普通聊天结束。";
                    client.recordAgentFeedback(session, feedback);
                    addStep(steps, trace, turn, "finishRejected", feedback);
                    continue;
                }
                String message = action.getMessage();
                if (message != null && message.trim().length() > 0) {
                    addStep(steps, trace, turn, "finish", "完成回答");
                    return new Result(message, null, steps, trace);
                }
                addStep(steps, trace, turn, "finishRejectedEmptyMessage", "finish 没有返回可显示的回答");
                continue;
            }

            if (action == null) {
                throw new IOException("模型没有返回有效的 Agent action");
            }
            if ("modifyFiles".equals(actionName) || "createFiles".equals(actionName)) {
                if ("execute".equals(intentName)) {
                    String feedback = "执行任务不能修改代码，请使用 runCommand 或 startCommand。";
                    client.recordAgentToolResult(session, action, feedback);
                    client.recordAgentFeedback(session, feedback);
                    addStep(steps, trace, turn, actionName + "Rejected", feedback);
                    continue;
                }
                boolean allowMissing = "createFiles".equals(actionName);
                List<SelectedFile> files;
                try {
                    files = fileReader.read(action.getPaths(), allowMissing);
                } catch (IOException ex) {
                    String error = "无法定位修改目标：" + safe(ex.getMessage());
                    client.recordAgentToolResult(session, action, error);
                    addStep(steps, trace, turn, actionName + "Rejected", error);
                    continue;
                }
                progress(listener, "Agent 正在生成" + (allowMissing ? "新文件" : "文件修改") + "预览...");
                ChangeResult generated = changeGenerator.generate(requirement, files,
                        conversationContext + "\n\nAgent 观察：\n" + observations,
                        steps, trace, listener);
                return new Result(null, generated, steps, trace);
            }

            String actionKey = actionKey(action);
            if (shouldDeduplicate(actionName) && !executedActionKeys.add(actionKey)) {
                String repeat = "重复工具调用已跳过：" + actionName;
                client.recordAgentToolResult(session, action, repeat);
                addStep(steps, trace, turn, "skipRepeatedAction", repeat);
                continue;
            }
            progress(listener, "正在" + displayAction(actionName) + "...");
            String result;
            try {
                result = toolExecutor.execute(action);
                if ("runCommand".equals(actionName) || "startCommand".equals(actionName)) {
                    commandAttempted = true;
                }
            } catch (Exception ex) {
                result = "工具执行失败：" + safe(ex.getMessage());
            }
            observations.append("\n--- turn ").append(turn).append(" action=").append(actionName)
                    .append(" ---\n").append(result);
            client.recordAgentToolResult(session, action, result);
            if (isProjectEvidenceAction(actionName)) {
                hasProjectEvidence = true;
            }
            if ("modify".equals(intentName)) {
                observedModifyPaths.addAll(targetResolver.collectObservedFiles(projectRoot, action, result));
            }
            addStep(steps, trace, turn, actionName, decisionSource + "：" + result);
            if (observations.length() > config.getMaxContextChars()) {
                String retained = ContextBudgeter.fitAgentObservations(observations.toString(),
                        config.getMaxContextChars());
                observations.setLength(0);
                observations.append(retained);
            }
        }
        if ("modify".equals(intentName) && !observedModifyPaths.isEmpty()) {
            return changes(requirement, conversationContext, observedModifyPaths, maxTurns,
                    "loopLimitConvertedToModify", observations, steps, trace, listener);
        }
        if ("modify".equals(intentName)) {
            return new Result("自动模式确认这是修改任务，但没有可靠定位到可修改文件。请补充目标文件路径。",
                    null, steps, trace);
        }
        return new Result(client.summarizeAgentObservationsStream(requirement, conversationContext,
                observations.toString(), listener == null ? null : new OpenAiCompatibleClient.StreamListener() {
                    @Override
                    public void onDelta(String delta) {
                        listener.onDelta(delta);
                    }
                }), null, steps, trace);
    }

    private Result changes(String requirement, String conversationContext, Set<String> paths, int turn,
                           String traceName, StringBuilder observations, List<String> steps,
                           List<AgentTraceStep> trace, Listener listener) throws Exception {
        List<SelectedFile> files = fileReader.read(new ArrayList<String>(paths), false);
        addStep(steps, trace, turn, traceName, paths.toString());
        ChangeResult generated = changeGenerator.generate(requirement, files,
                conversationContext + "\n\nAgent 观察：\n" + observations,
                steps, trace, listener);
        return new Result(null, generated, steps, trace);
    }

    private void progress(Listener listener, String message) {
        if (listener != null) {
            listener.onProgress(message);
        }
    }

    private void addStep(List<String> steps, List<AgentTraceStep> trace, int turn, String action, String detail) {
        steps.add("第" + turn + "轮：" + action + (detail == null || detail.length() == 0 ? "" : "：" + detail));
        trace.add(new AgentTraceStep(turn, action, "", detail == null ? "" : detail));
    }

    private boolean shouldDeduplicate(String action) {
        return action != null && (action.startsWith("read") || "findFiles".equals(action)
                || "searchText".equals(action) || "fileOutline".equals(action)
                || "projectSummary".equals(action) || "listProjectTree".equals(action));
    }

    private boolean isProjectEvidenceAction(String action) {
        return action != null && ("projectSummary".equals(action) || "listProjectTree".equals(action)
                || "findFiles".equals(action) || "fileOutline".equals(action)
                || "readSymbol".equals(action) || "readFiles".equals(action)
                || "readFileRange".equals(action) || "readAroundText".equals(action)
                || "searchText".equals(action));
    }

    private boolean requiresProjectEvidence(String requirement) {
        String value = requirement == null ? "" : requirement.trim();
        if (value.length() == 0) {
            return false;
        }
        return value.matches("(?is).*\\.(java|xml|json|yml|yaml|properties|js|ts|vue|html|css|sql|py|go|cs|cpp|c|md)\\b.*")
                || value.contains("项目") || value.contains("工程") || value.contains("文件")
                || value.contains("目录") || value.contains("当前代码") || value.contains("这段代码")
                || value.contains("这个文件") || value.contains("这个类") || value.contains("这个方法")
                || value.contains("配置文件") || value.contains("报错") || value.contains("编译失败");
    }

    private boolean isStandaloneCreationRequest(String requirement) {
        String value = requirement == null ? "" : requirement.trim();
        if (!(value.contains("创建") || value.contains("生成") || value.contains("新建") || value.contains("写一个"))) {
            return false;
        }
        return !(value.contains("当前") || value.contains("现有") || value.contains("已有")
                || value.contains("修改") || value.contains("修复") || value.contains("重构")
                || value.contains("这个文件") || value.contains("这个项目"));
    }

    List<String> inferStandaloneCreationPaths(String requirement) {
        List<String> paths = new ArrayList<String>();
        String value = requirement == null ? "" : requirement.trim();
        Matcher explicit = Pattern.compile("(?i)([\\w\\-./\\u4e00-\\u9fa5]+\\.(?:html?|css|js|ts|py|java|go|cs|cpp|c|sql|md|json|xml|ya?ml))")
                .matcher(value);
        while (explicit.find()) {
            String path = explicit.group(1).replace('\\', '/');
            if (!paths.contains(path)) {
                paths.add(path);
            }
        }
        if (!paths.isEmpty()) {
            return paths;
        }
        String lower = value.toLowerCase();
        if (lower.contains("2048")) {
            paths.add("2048-game.html");
        } else if (value.contains("贪吃蛇") || lower.contains("snake")) {
            paths.add("snake-game.html");
        } else if (value.contains("小游戏") || value.contains("网页") || value.contains("页面")
                || lower.contains("html") || lower.contains("web")) {
            paths.add("index.html");
        } else if (lower.contains("python") || lower.contains(".py")) {
            paths.add("main.py");
        } else if (lower.contains("java")) {
            paths.add("Main.java");
        }
        return paths;
    }

    private String displayAction(String action) {
        if ("createFiles".equals(action)) return "创建新文件预览";
        if ("modifyFiles".equals(action)) return "生成修改预览";
        if ("readFiles".equals(action)) return "读取相关文件";
        if ("searchText".equals(action)) return "搜索相关内容";
        if ("projectSummary".equals(action)) return "了解项目结构";
        if ("listProjectTree".equals(action)) return "查看项目目录";
        return "处理任务";
    }

    private String actionKey(AgentAction action) {
        return String.valueOf(action.getAction()) + "|" + action.getPaths() + "|"
                + action.getQuery() + "|" + action.getPattern() + "|" + action.getStartLine()
                + "|" + action.getEndLine();
    }

    private String safe(String value) {
        return value == null || value.trim().length() == 0 ? "未知错误" : value.trim();
    }
}
