package com.company.aicoding.context;

import com.company.aicoding.config.AppConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import okhttp3.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Counts complete requests, including tools and images, and never edits local source files. */
public final class RequestContextManager {
    public static final int AUTO_COMPACT_PERCENT = 85;
    @FunctionalInterface public interface HistorySummarizer {
        String summarize(String history) throws IOException;
    }
    private HistorySummarizer historySummarizer;

    public static final class Usage {
        public final int used, inputBudget, window, output, margin, before;
        public final boolean exact, submitted;

        private Usage(int used, int window, int output, int margin, int before, boolean exact, boolean submitted) {
            this.used = used;
            this.window = window;
            this.output = output;
            this.margin = margin;
            this.inputBudget = window - output - margin;
            this.before = before;
            this.exact = exact;
            this.submitted = submitted;
        }

        public static Usage estimate(AppConfig config, String history, String draft) {
            int window = Math.min(config.getContextWindowTokens(), config.getModelWindowTokens());
            int output = Math.min(config.getMaxTokens(), Math.max(256, window / 2));
            int used = estimatedTextTokens(history) + estimatedTextTokens(draft);
            return new Usage(used, window, output, safetyMargin(window), used, false, false);
        }
    }

    public static int estimatedTextTokens(String text) {
        return text == null ? 0 : text.getBytes(StandardCharsets.UTF_8).length;
    }

    private static int safetyMargin(int window) {
        return Math.max(128, Math.min(2048, window / 20));
    }
    private final AppConfig config;
    private final ObjectMapper mapper = new ObjectMapper();
    private final OkHttpClient metadata = new OkHttpClient.Builder().connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS).callTimeout(4, TimeUnit.SECONDS).build();
    private Integer detectedWindow;
    private boolean checkedWindow, tokenizerUnavailable;
    private boolean exactCount;
    private String status = "";
    private Usage usage;
    public RequestContextManager(AppConfig config) { this.config = config; }
    public String getStatus() { return status; }
    public Usage getUsage() { return usage; }
    public void setHistorySummarizer(HistorySummarizer summarizer) { historySummarizer = summarizer; }
    public boolean acceptServerWindowError(String error) {
        java.util.regex.Matcher match=java.util.regex.Pattern.compile(
                "(?i)(?:maximum context length(?: is| of)?|max_model_len|最大上下文长度)[^0-9]{0,40}(\\d{4,8})").matcher(error);
        if(!match.find())return false;
        try { int value=Integer.parseInt(match.group(1));if(value<1024||value>4000000)return false;
            detectedWindow=value;checkedWindow=true;return true;
        } catch(NumberFormatException ex){return false;}
    }
    private Request.Builder authorized(String url) {
        Request.Builder request = new Request.Builder().url(url);
        if (!config.getApiKey().isEmpty()) request.header("Authorization", "Bearer " + config.getApiKey());
        return request;
    }
    public int window() {
        if (!checkedWindow && config.isAutoDetectModelWindow()) {
            checkedWindow = true;
            try (Response response = metadata.newCall(authorized(config.getApiBaseUrl() + "/models").get().build()).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    for (JsonNode model : mapper.readTree(response.body().string()).path("data")) {
                        if (!config.getModel().equals(model.path("id").asText())) continue;
                        for (String field : Arrays.asList("max_model_len", "context_length", "context_window")) {
                            int value = model.path(field).asInt(0);
                            if (value >= 1024) { detectedWindow = value; break; }
                        }
                    }
                }
            } catch (IOException ignored) { }
        }
        return Math.min(config.getContextWindowTokens(), detectedWindow == null ? config.getModelWindowTokens() : detectedWindow);
    }
    public int safeOutputTokens(int desired) { return Math.min(desired, Math.max(256, window() / 2)); }

    @SuppressWarnings("unchecked")
    public Map<String, Object> prepare(Map<String, Object> original) throws IOException {
        Map<String, Object> request = mapper.readValue(mapper.writeValueAsString(original), LinkedHashMap.class);
        int window = window(), output = safeOutputTokens(((Number)request.getOrDefault("max_tokens", config.getMaxTokens())).intValue());
        request.put("max_tokens", output);
        int margin = safetyMargin(window);
        int inputBudget = window - output - margin;
        List<Map<String, Object>> messages = (List<Map<String, Object>>)request.get("messages");
        if (messages == null || messages.isEmpty()) throw new IOException("请求缺少 messages，无法管理上下文。");
        int before = tokens(request), count = before;
        boolean compressed = false;
        if ((long)count * 100 >= (long)inputBudget * AUTO_COMPACT_PERCENT && summarizeOldHistory(messages)) {
            compressed = true;
            count = tokens(request);
        }
        // Preserve every tool call and its corresponding result. Summarize only text, never arguments.
        for (int pass = 0; (long)count * 100 >= (long)inputBudget * AUTO_COMPACT_PERCENT && pass < 5; pass++) {
            int latestUser = -1;
            for (int i = 0; i < messages.size(); i++) if ("user".equals(messages.get(i).get("role"))) latestUser = i;
            long textChars=0;
            for(Map<String,Object> message:messages)
                if(!"system".equals(message.get("role"))&&!"developer".equals(message.get("role")))textChars+=textCharacters(message.get("content"));
            double charsPerToken=Math.max(.2,Math.min(4.,textChars/(double)Math.max(1,count)));
            long targetChars=(long)(inputBudget*.8*charsPerToken/(pass+1));
            boolean changed = false;
            for (int i = 0; i < messages.size(); i++) {
                Map<String, Object> message = messages.get(i);
                String role = String.valueOf(message.get("role"));
                if ("system".equals(role) || "developer".equals(role)) continue;
                Object content = message.get("content");
                int textLimit=(int)Math.max(180,Math.min(Integer.MAX_VALUE,targetChars*textCharacters(content)/Math.max(1,textChars)));
                if (content instanceof String) {
                    String value = (String)content;
                    if (i == latestUser) {
                        String replacement = compactReferenceSections(value, textLimit);
                        if (!replacement.equals(value)) { message.put("content", replacement); changed = true; }
                    } else if (value.length() > textLimit) {
                        message.put("content", summarize(value, textLimit)); changed = true;
                    }
                } else if (content instanceof List) {
                    for (Object partObject : (List<?>)content) {
                        if (!(partObject instanceof Map)) continue;
                        Map<String, Object> part = (Map<String, Object>)partObject;
                        Object text = part.get("text");
                        if (!(text instanceof String)) continue;
                        String value = (String)text;
                        String replacement = i == latestUser ? compactReferenceSections(value, textLimit) : summarize(value, textLimit);
                        if (!replacement.equals(value)) { part.put("text", replacement); changed = true; }
                    }
                }
            }
            if (!changed) break;
            compressed = true; count = tokens(request);
        }
        // Output is a ceiling, not a fixed allocation. Prefer a shorter continuation over rejecting usable input.
        if (count > inputBudget && count + margin + 256 <= window) {
            output = Math.min(output, window - margin - count);
            request.put("max_tokens", output);
            inputBudget = window - output - margin;
        }
        if (count > inputBudget) throw new IOException("当前问题、系统规则或工具定义超过上下文预算；已压缩可压缩的历史与参考内容，"
                + "但不会删改当前问题或工具参数。请提高总上下文 Token / 核对模型窗口，或分拆问题。输入"
                + (exactCount ? " " : "估算 ") + count + "，可用 " + inputBudget + " Token。");
        usage = new Usage(count, window, output, margin, before, exactCount, true);
        status = "上下文" + (exactCount ? "输入 " : "估算输入 ") + count + " / " + inputBudget
                + " Token；总预算 " + window + "；输出预留 " + output
                + (detectedWindow == null ? "（模型窗口采用手动值）" : "（已对齐服务窗口 " + detectedWindow + "）")
                + (compressed ? "；已压缩历史/参考摘录：" + before + " → " + count : "");
        return request;
    }

    @SuppressWarnings("unchecked")
    private boolean summarizeOldHistory(List<Map<String, Object>> messages) throws IOException {
        if (historySummarizer == null) return false;
        for (Map<String, Object> message : messages) {
            if (!"user".equals(message.get("role"))) continue;
            Object content = message.get("content");
            if (content instanceof String) {
                String replacement = summarizeHistorySection((String)content);
                if (replacement != null) {
                    message.put("content", replacement);
                    return true;
                }
            } else if (content instanceof List) {
                for (Object entry : (List<?>)content) {
                    if (!(entry instanceof Map)) continue;
                    Map<String, Object> part = (Map<String, Object>)entry;
                    Object value = part.get("text");
                    if (!(value instanceof String)) continue;
                    String replacement = summarizeHistorySection((String)value);
                    if (replacement != null) {
                        part.put("text", replacement);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private String summarizeHistorySection(String content) throws IOException {
        String heading = "项目对话滚动摘要：\n";
        int start = content.indexOf(heading);
        String ending = "\n\n最近对话：";
        if (start < 0) {
            heading = "已压缩的历史任务摘要（仅用于理解追问，不可替代上述本地状态）：\n";
            start = content.indexOf(heading);
            ending = "\n\n最近用户意图";
        }
        if (start < 0) return null;
        int body = start + heading.length();
        int end = content.indexOf(ending, body);
        if (end < 0 || end - body < 900 || start > 12000) return null;
        for (String goal : Arrays.asList("\n用户当前目标：", "\n用户目标：", "\n用户消息：", "\n用户需求：")) {
            int position = content.indexOf(goal);
            if (position >= 0 && position < end) return null;
        }
        try {
            String summary = historySummarizer.summarize(content.substring(body, end));
            if (summary != null && !summary.trim().isEmpty() && summary.length() < end - body) {
                return content.substring(0, body) + summary.trim() + content.substring(end);
            }
        } catch (IOException ex) {
            if (Thread.currentThread().isInterrupted()) throw ex;
        }
        return null;
    }

    private int tokens(Map<String, Object> request) throws IOException {
        if (!tokenizerUnavailable) {
            Map<String, Object> payload = new LinkedHashMap<String, Object>();
            for (String key : Arrays.asList("model", "messages", "tools", "chat_template_kwargs"))
                if (request.containsKey(key)) payload.put(key, request.get(key));
            payload.put("add_generation_prompt", true);
            String base = config.getApiBaseUrl().replaceFirst("/v1$", "");
            try (Response response = metadata.newCall(authorized(base + "/tokenize")
                    .post(RequestBody.create(MediaType.parse("application/json"), mapper.writeValueAsString(payload))).build()).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    JsonNode root = mapper.readTree(response.body().string());
                    if (root.path("count").isIntegralNumber() && root.path("count").asInt(-1) >= 0) {
                        exactCount = true; return root.path("count").asInt();
                    }
                }
            } catch (IOException ignored) { }
            tokenizerUnavailable = true;
        }
        exactCount = false;
        // Conservative UTF-8 byte estimate, not a claim of exact tokenizer compatibility.
        return (int)Math.min(Integer.MAX_VALUE, estimate(request.get("messages")) + estimate(request.get("tools")) + 64);
    }
    private long estimate(Object value) throws IOException {
        if (value == null) return 0;
        if (value instanceof String) return ((String)value).getBytes(StandardCharsets.UTF_8).length;
        if (value instanceof List) { long count=0; for (Object item : (List<?>)value) count+=estimate(item)+8; return count; }
        if (value instanceof Map) {
            Map<?,?> map = (Map<?,?>)value;
            if ("image_url".equals(map.get("type"))) return 4096; // Image estimate; server tokenizer is preferred.
            long count=0; for (Map.Entry<?,?> entry:map.entrySet()) count+=String.valueOf(entry.getKey()).length()+estimate(entry.getValue())+8;
            return count;
        }
        return String.valueOf(value).length();
    }
    private long textCharacters(Object value){
        if(value instanceof String)return ((String)value).length();
        long chars=0;
        if(value instanceof List)for(Object part:(List<?>)value)
            if(part instanceof Map&&((Map<?,?>)part).get("text") instanceof String)chars+=((String)((Map<?,?>)part).get("text")).length();
        return chars;
    }

    private String compactReferenceSections(String value, int limit) {
        String[] goals={"用户消息：", "用户目标：", "用户当前目标：", "用户需求：", "User goal:"};
        int goalAt=-1;
        for(String marker:goals){int at=value.indexOf(marker);if(at>=0&&(goalAt<0||at<goalAt))goalAt=at;}
        if(goalAt>0&&value.substring(0,goalAt).matches("(?s).*(历史|摘要|Conversation context).*"))
            value=summarize(value.substring(0,goalAt),limit)+"\n"+value.substring(goalAt);
        // Generated outline/progress/tail are working memory, not the user's original instructions.
        int planAt = value.indexOf("\n全文提纲：");
        int continueAt = value.indexOf("\n继续写下一段", planAt < 0 ? 0 : planAt);
        if (planAt >= 0 && continueAt > planAt) {
            value = value.substring(0, planAt) + "\n全文提纲：\n"
                    + summarize(value.substring(planAt, continueAt), Math.max(180, limit / 2))
                    + value.substring(continueAt);
        }
        // Current request is protected. Only explicitly labelled reference/history data is compressible.
        String[] markers={"=== FILE START ===", "本次消息的只读参考附件", "[本地知识库自动检索：", "Project observations:", "参考上下文：", "目前工具观察结果：", "本轮已经得到的工具观察：", "User-selected candidate files:"};
        int first = -1;
        for (String marker : markers) { int at = value.indexOf(marker); if (at >= 0 && (first < 0 || at < first)) first = at; }
        if (first < 0) return value;
        int end=value.length();
        for(String marker:Arrays.asList("\n全文提纲：","\n为此长文档","\n本次只生成文件：")){
            int at=value.indexOf(marker,first+1);if(at>=0)end=Math.min(end,at);
        }
        return value.substring(0,first) + summarize(value.substring(first,end), limit) + value.substring(end);
    }

    /** Local extractive memory keeps exact facts/identifiers rather than inventing a semantic summary. */
    public static String summarize(String source, int limit) {
        if (source.length() <= limit) return source;
        int head=Math.min(limit/3,1000),tail=Math.max(0,limit/3);
        StringBuilder result = new StringBuilder(source.substring(0, head));
        result.append("\n[上下文摘录已压缩；文件仍在本地，必要时重新读取或查询；摘录不是完整原文]\n");
        for (String line : source.split("\\r?\\n")) {
            if (result.length() >= limit-tail-80) break;
            if (line.matches("(?i).*(目标|需求|必须|禁止|未完成|待确认|失败|错误|路径|文件|表名|字段|SQL|NEXT_LINE|PENDING_PATHS|READ_FAILED|=== FILE|^#|\\.(java|md|txt|sql)|\\b\\d+\\b).*")) {
                String piece=line.substring(0,Math.min(line.length(),Math.max(0,limit-tail-result.length()-80)));
                if (!piece.isEmpty()) result.append(piece).append('\n');
            }
        }
        result.append("\n[最新末尾]\n").append(source.substring(Math.max(head,source.length()-tail)));
        return result.toString();
    }
}
