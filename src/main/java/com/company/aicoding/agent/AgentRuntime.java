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

    private List<SelectedFile> readVisualFiles(List<String> paths) throws IOException {
        List<String> images = new ArrayList<String>();
        if (paths != null) for (String path : paths) {
            if (path != null && path.toLowerCase(java.util.Locale.ENGLISH).matches(".*\\.(png|jpe?g|gif|bmp|webp|pdf)$")) {
                if(path.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")){if(images.isEmpty())images.add(path);break;}
                images.add(path);if(images.size()>=2)break;
            }
        }
        return images.isEmpty() ? new ArrayList<SelectedFile>() : fileReader.read(images, false);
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
        toolRegistry.setReferencePaths(hints);
        Set<String> referenceSet=new java.util.HashSet<String>(hints),visitedReferences=new java.util.HashSet<String>();
        List<SelectedFile> visualFiles = hints.size()<=2?readVisualFiles(hints):new ArrayList<SelectedFile>();
        client.setVisualAttachments(visualFiles);
        String agentRequirement = requirement;
        boolean officeTask=com.company.aicoding.office.OfficeTools.isOfficeRequest(requirement)||(conversationContext!=null&&conversationContext.contains("用户选择办公模板："));
        if(officeTask)intentName="inspect";
        com.company.aicoding.ai.LongDocumentGenerator.ResumeTask resume =
                com.company.aicoding.ai.LongDocumentGenerator.findResumeTask(projectRoot, requirement, hints);
        if (!officeTask && resume != null && com.company.aicoding.ai.LongDocumentGenerator.requestedLength(requirement) == 0) {
            String path = projectRoot.getCanonicalFile().toURI().relativize(resume.target.toURI()).getPath();
            progress(listener, "已找到未完成文档 " + path + "，继续已保存的增量草稿。");
            java.util.List<SelectedFile> files = fileReader.read(java.util.Collections.singletonList(path), true);
            return new Result(null, changeGenerator.generate(resume.requirement, files,
                    conversationContext + "\n用户本次追加要求：" + requirement,
                    steps, trace, listener), steps, trace);
        }
        if (!officeTask && com.company.aicoding.ai.LongDocumentGenerator.requestedLength(requirement) > 0
                && !requirement.matches("(?s).*(修改|修复|重构).*")) {
            List<String> documentPaths = inferStandaloneCreationPaths(requirement);
            if (documentPaths.size() == 1 && documentPaths.get(0).matches("(?i).*\\.(md|txt)$")) {
                progress(listener, "已启用长文档分段生成，完成的段落将自动保存草稿。");
                List<SelectedFile> files = fileReader.read(documentPaths, true);
                StringBuilder documentContext = new StringBuilder(conversationContext == null ? "" : conversationContext);
                if (!hints.isEmpty()) {
                    for (String hint : hints) {
                        if (documentContext.length() >= 12000) break;
                        String normalized = com.company.aicoding.project.ProjectPaths.normalizeSafeRelativeFilePath(projectRoot.getCanonicalFile(), hint);
                        File referenceFile = new File(projectRoot, normalized).getCanonicalFile();
                        com.company.aicoding.project.FileContextReader.ensureInsideRoot(projectRoot.getCanonicalFile(), referenceFile);
                        String source;
                        if (com.company.aicoding.project.ProjectFileTypes.isEditableTextFile(referenceFile))
                            source = com.company.aicoding.project.TextRangeReader.read(referenceFile, normalized, 1, 120, Math.max(500, 12000-documentContext.length()));
                        else {
                            java.util.List<SelectedFile> references=fileReader.read(java.util.Collections.singletonList(normalized),false);
                            source=references.isEmpty()?"":references.get(0).getContent();
                            if(source==null)source="";
                        }
                        documentContext.append("\n参考文件：").append(normalized).append('\n')
                                .append(source.substring(0, Math.min(source.length(), Math.max(0, 12000 - documentContext.length()))));
                    }
                }
                return new Result(null, changeGenerator.generate(requirement, files, documentContext.toString(),
                        steps, trace, listener), steps, trace);
            }
        }
        boolean standaloneCreation = !officeTask && isStandaloneCreationRequest(requirement);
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
            String hintSummary = describeHints(hints, requirement);
            observations.append("User-selected candidate files: ").append(hintSummary).append('\n');
            agentRequirement += "\n\nUser-selected candidate files: " + hintSummary
                    + ". Selected images and PDF page images are attached visually; other files are path hints only. "
                    + "Decide whether reading any is useful for the request. Do not read every selected file by default. "
                    + "Prefer these paths before searching the whole project unless they are insufficient.";
            addStep(steps, trace, 0, "selectedCandidates", hintSummary);
        }
        OpenAiCompatibleClient.AgentSession session = client.startAgentSession(agentRequirement, conversationContext);
        client.attachVisualFiles(session, visualFiles);
        AutoModifyTargetResolver targetResolver = new AutoModifyTargetResolver();
        Set<String> observedModifyPaths = new LinkedHashSet<String>();
        Set<String> executedActionKeys = new LinkedHashSet<String>();
        int repeated=0;
        boolean commandResultObserved = false;
        boolean operationAttempted=false,executionDenied=false;
        boolean requiresFileOperation=AgentIntentResolver.isFileOperationRequest(requirement);
        boolean hasProjectEvidence = false;
        boolean needsProjectEvidence = !"execute".equals(intentName) && requiresProjectEvidence(requirement);
        int maxTurns = "execute".equals(intentName)
                ? Math.max(config.getAgentMaxTurns(), 12) : config.getAgentMaxTurns();

        for (int turn = 1; turn <= maxTurns; turn++) {
            if (Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException("任务已中断");
            progress(listener, "第"+turn+"/"+maxTurns+"轮 · 等待模型规划下一步");
            long modelStarted=System.nanoTime();
            AgentAction action = client.decideAgentAction(session, agentRequirement, conversationContext,
                    observations.toString() + "\n\n可用工具：\n" + toolRegistry.describeForPrompt());
            addStep(steps,trace,turn,"modelTiming","模型返回耗时 "+((System.nanoTime()-modelStarted)/1000000)+" 毫秒；"+client.getLastContextStatus());
            String actionName = action == null || action.getAction() == null ? "" : action.getAction().trim();
            String decisionSource = action != null && action.isNativeToolCall() ? "原生工具调用" : "JSON 兼容调用";

            if ("finish".equals(actionName)) {
                if (needsProjectEvidence && !hasProjectEvidence&&!operationAttempted&&!executionDenied) {
                    String feedback = "用户的问题需要依据当前项目作答，但尚未读取、搜索或查看任何项目内容。"
                            + "请先选择最小且相关的项目工具，再根据实际结果回答；不要凭目录名或猜测作答。";
                    client.recordAgentFeedback(session, feedback);
                    addStep(steps, trace, turn, "finishRejectedNoEvidence", feedback);
                    continue;
                }
                if(requiresFileOperation&&!operationAttempted){
                    String feedback="这是用户请求的文件操作。请使用 deleteFile/moveFile/copyFile/restoreFile 工具，由客户端进行权限确认或拒绝；不能未经尝试就声称不具备能力。";
                    client.recordAgentFeedback(session,feedback);addStep(steps,trace,turn,"fileOperationNotAttempted",feedback);continue;
                }
                if ("execute".equals(intentName) && !commandResultObserved&&!executionDenied&&!operationAttempted) {
                    String feedback = "执行任务必须先获得一次真实命令状态，不能只返回普通回答。"
                            + "请调用 runCommand/startCommand；若用户拒绝、工具失败或只得到打开窗口提示，不构成执行证据。";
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
                    if(hints.size()>2&&requirement.matches("(?s).*(所有|全部|通读|逐个|每个).*"))message+="\n\n参考范围：共"+hints.size()+"个候选文件，本轮访问"+visitedReferences.size()+"个（可能仅部分内容），不能视为已完整阅读全部文档。";
                    return new Result(message, null, steps, trace);
                }
                addStep(steps, trace, turn, "finishRejectedEmptyMessage", "finish 没有返回可显示的回答");
                continue;
            }

            if (action == null) {
                throw new IOException("模型没有返回有效的 Agent action");
            }
            if (("modifyFiles".equals(actionName) || "createFiles".equals(actionName))
                    && action.getPaths().toString().toLowerCase(java.util.Locale.ROOT).matches(".*\\.(docx|xlsx|pptx).*")) {
                String feedback="办公二进制文件请使用enableTools(query=office)，再officeRead/officeWrite操作，不可使用代码修改工具。";
                client.recordAgentToolResult(session,action,feedback);observations.append('\n').append(feedback);continue;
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
            boolean visualRead="readFiles".equals(actionName)&&action.getPaths().toString().toLowerCase(java.util.Locale.ROOT).matches(".*\\.(png|jpe?g|gif|bmp|webp|pdf).*" );
            if (shouldDeduplicate(actionName) && !visualRead && !executedActionKeys.add(actionKey)) {
                String repeat = "重复工具调用已跳过：" + actionName;
                observations.append('\n').append(repeat).append("。若已读取充分，请直接回答；需要回查或读取后文时，请明确调整查询或行范围。");
                client.recordAgentToolResult(session, action, repeat);
                addStep(steps, trace, turn, "skipRepeatedAction", repeat);
                if(++repeated>=2)return new Result("连续两次重复调用且没有新进展，已停止空转。请缩小目标或补充线索。\n"+
                        client.summarizeAgentObservationsStream(requirement,conversationContext,observations.toString(),null),null,steps,trace);
                continue;
            }
            repeated=0;
            progress(listener, "第"+turn+"/"+maxTurns+"轮 · 正在" + displayAction(actionName)+" · "+
                    brief(action.getPaths().isEmpty()?action.getQuery():action.getPaths().toString()));
            long toolStarted=System.nanoTime();
            String result;
            try {
                if(actionName.matches("(?:deleteFile|moveFile|copyFile|restoreFile|createDirectory)"))operationAttempted=true;
                result = "enableTools".equals(actionName)?client.enableAgentTools(session,action.getQuery()):toolExecutor.execute(action);
                if(result.contains("用户拒绝")||result.contains("用户未授权"))executionDenied=true;
                if(actionName.matches("(?:deleteFile|moveFile|copyFile|restoreFile|createDirectory)")&&(result.startsWith("操作已完成")||result.startsWith("已恢复")||result.startsWith("已创建"))){hasProjectEvidence=true;commandResultObserved=true;}
                if ("runCommand".equals(actionName) || "startCommand".equals(actionName)||"startInteractiveCommand".equals(actionName)
                        || "readCommandOutput".equals(actionName)) {
                    commandResultObserved = commandResultObserved || hasVerifiedCommandState(result);
                }
            } catch (Exception ex) {
                result = "工具执行失败：" + safe(ex.getMessage());
            }
            if(visualRead)result+="\n视觉参考按次最多载入2张图片或1份PDF的前几页，其他未载入；此前工具读取的图片不持续累积，需要时重新 readFiles。";
            if(actionName.matches("(?:readFiles|readFileRange|readAroundText|readSymbol|fileOutline)")&&!result.startsWith("工具执行失败")){
                for(String path:action.getPaths())if(referenceSet.contains(path)&&!result.contains("SKIP "+path)&&!result.contains("READ_FAILED "+path))visitedReferences.add(path);
                if(!hints.isEmpty())result+="\n参考资料已访问 "+visitedReferences.size()+" / "+hints.size()+" 个（含部分读取，不等于全部正文已读）。";
            }
            progress(listener,"第"+turn+"轮 · "+displayAction(actionName)+"返回，耗时"+((System.nanoTime()-toolStarted)/1000000)+"毫秒 · "+brief(result));
            result=boundedResult(result,action);
            if(actionName.matches("(?:deleteFile|moveFile|copyFile|restoreFile|createDirectory|runCommand|startCommand|startInteractiveCommand|writeCommandInput|officeWrite)"))executedActionKeys.clear();
            if(actionName.equals("officeRead")||actionName.equals("officeWrite"))hasProjectEvidence=true;
            observations.append("\n--- turn ").append(turn).append(" action=").append(actionName)
                    .append(" ---\n").append(result);
            client.recordAgentToolResult(session, action, result);
            if ("readFiles".equals(actionName)) {
                try {
                    List<SelectedFile> readImages = readVisualFiles(action.getPaths());
                    client.attachVisualFiles(session, readImages);
                    if(!readImages.isEmpty())visualFiles.clear();
                    for (SelectedFile image : readImages) {
                        boolean exists = false;
                        for (SelectedFile prior : visualFiles) {
                            if (prior.getRelativePath().equals(image.getRelativePath())) exists = true;
                        }
                        if (!exists) visualFiles.add(image);
                    }
                    client.setVisualAttachments(visualFiles);
                } catch (IOException ex) {
                    client.recordAgentFeedback(session, "图片读取失败：" + ex.getMessage());
                }
            }
            if (isProjectEvidenceAction(actionName) && !result.startsWith("工具执行失败")
                    && !result.startsWith("SKIP") && !result.startsWith("READ_FAILED")
                    && !result.startsWith("未找到")) {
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
        return new Result("已达到本次工具轮次上限（" + maxTurns + "轮），以下为当前进展，尚不代表任务全部完成。可提高设置中的工具轮次或继续追问。\n\n" + client.summarizeAgentObservationsStream(requirement, conversationContext,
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
        return action != null && ((!"readCommandOutput".equals(action)&&action.startsWith("read")) || "findFiles".equals(action)
                || "searchText".equals(action) || "fileOutline".equals(action)
                || "projectSummary".equals(action) || "listProjectTree".equals(action));
    }

    private String brief(String text){if(text==null)return "";String value=text.replace('\n',' ');return value.substring(0,Math.min(140,value.length()));}
    private String boundedResult(String value,AgentAction action)throws IOException{
        int limit=Math.max(1600,Math.min(6000,config.getContextWindowTokens()/4));if(value.length()<=limit)return value;
        java.nio.file.Path directory=projectRoot.getCanonicalFile().toPath().resolve(".codewise-tool-cache");
        if(java.nio.file.Files.isSymbolicLink(directory)||!directory.toFile().getCanonicalFile().toPath().startsWith(projectRoot.getCanonicalFile().toPath()))return value.substring(0,limit)+"\n[工具结果过长，缓存路径异常；请缩小查询或按行重读原文件]";
        java.nio.file.Files.createDirectories(directory);String name=java.util.UUID.randomUUID()+".txt";
        java.nio.file.Files.write(directory.resolve(name),value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if("readFileRange".equals(action.getAction())){
            int cut=value.lastIndexOf('\n',limit);if(cut>0){String prefix=value.substring(0,cut);java.util.regex.Matcher rows=java.util.regex.Pattern.compile("(?m)^(\\d+): ").matcher(prefix);int last=0;while(rows.find())last=Integer.parseInt(rows.group(1));if(last>0)return prefix+"\nNEXT_LINE="+(last+1)+"，外层预算仅发送到第"+last+"行，请从下一行继续读取原文件，不要按原请求结束行跳过未发送内容。\n[完整本次结果缓存：.codewise-tool-cache/"+name+"]";}
        }
        return value.substring(0,limit)+"\n[仅展示前部；完整工具结果位于 .codewise-tool-cache/"+name+"，可 readFileRange 继续读取，不能视为已读完]";
    }
    private boolean hasVerifiedCommandState(String result) {
        if (result == null) {
            return false;
        }
        return result.contains("COMMAND_RESULT state=completed")
                || result.contains("COMMAND_RESULT state=failed")
                || result.contains("COMMAND_RESULT state=timed_out")
                || result.contains("COMMAND_SESSION state=running")
                || result.contains("COMMAND_SESSION state=completed")
                || result.contains("COMMAND_SESSION state=failed")
                || result.contains("COMMAND_SESSION state=timed_out")
                || result.contains("COMMAND_SESSION state=stopped");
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

    static String describeHints(List<String> paths, String requirement) {
        List<String> ordered = new ArrayList<String>(paths);
        final String request = requirement == null ? "" : requirement.toLowerCase(java.util.Locale.ROOT);
        java.util.Collections.sort(ordered, (a, b) -> Boolean.compare(
                request.contains(new File(b).getName().toLowerCase(java.util.Locale.ROOT)),
                request.contains(new File(a).getName().toLowerCase(java.util.Locale.ROOT))));
        StringBuilder result = new StringBuilder();
        int count = 0;
        for (String path : ordered) {
            if (count >= 16 || result.length() + path.length() > 2200) break;
            result.append(path).append('\n'); count++;
        }
        if (count < paths.size()) result.append("[共选中").append(paths.size()).append("个文件，仅列出")
                .append(count).append("个候选路径；其余文件仍可通过 findFiles 按用户指定名称定位并读取。]");
        return result.toString();
    }

    List<String> inferStandaloneCreationPaths(String requirement) {
        List<String> paths = new ArrayList<String>();
        String value = requirement == null ? "" : requirement.trim();
        if (com.company.aicoding.ai.LongDocumentGenerator.requestedLength(value) > 0) {
            Matcher document = Pattern.compile("([\\w\\-./\\u4e00-\\u9fa5]+\\.(?:md|txt))\\b", Pattern.CASE_INSENSITIVE).matcher(value);
            paths.add(document.find() ? document.group(1) : "长文档.md");
            return paths;
        }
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
        if("runCommand".equals(action)||"startCommand".equals(action)||"startInteractiveCommand".equals(action))return "执行终端命令";
        if("readCommandOutput".equals(action))return "等待命令输出";
        if("writeCommandInput".equals(action))return "向程序发送输入";
        if("fetchWebPage".equals(action))return "读取网页正文";
        if("listReferences".equals(action))return "检索勾选的参考文件";
        if("environmentInfo".equals(action))return "探测开发环境";
        if("deleteFile".equals(action))return "执行可恢复删除（可能等待授权）";
        if("moveFile".equals(action))return "移动或重命名文件（可能等待授权）";
        if("copyFile".equals(action))return "复制文件（可能等待授权）";
        if("readFileRange".equals(action))return "按行读取文件";
        if("fileOutline".equals(action))return "读取文件大纲";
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
