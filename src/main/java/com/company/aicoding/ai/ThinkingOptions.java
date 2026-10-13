package com.company.aicoding.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Only adds thinking controls; a custom template cannot replace messages or credentials. */
public final class ThinkingOptions {
    public static final String DEFAULT_TEMPLATE = "{\"chat_template_kwargs\":{\"enable_thinking\":${enabled}}}";
    private ThinkingOptions() { }

    public static Map<String, Object> parameters(String format, String template, boolean enabled) throws IOException {
        String json;
        if ("flat".equals(format)) json = "{\"enable_thinking\":" + enabled + "}";
        else if ("deepseek".equals(format)) json = "{\"thinking\":{\"type\":\"" + (enabled ? "enabled" : "disabled") + "\"}}";
        else if ("effort".equals(format)) json = "{\"reasoning_effort\":\"" + (enabled ? "high" : "none") + "\"}";
        else if ("custom".equals(format)) {
            if (template == null || !template.contains("${enabled}"))
                throw new IOException("自定义思考参数必须包含 ${enabled}，发送时替换为 true 或 false。");
            json = template.replace("${enabled}", String.valueOf(enabled));
        } else if ("qwen".equals(format)) json = DEFAULT_TEMPLATE.replace("${enabled}", String.valueOf(enabled));
        else throw new IOException("未知思考参数格式：" + format);
        Map<String, Object> values;
        try { values = new ObjectMapper().readValue(json, new TypeReference<LinkedHashMap<String, Object>>() { }); }
        catch (IOException ex) { throw new IOException("思考参数必须是合法 JSON 对象。", ex); }
        if (values == null || values.isEmpty()) throw new IOException("思考参数不能为空。");
        for (String key : values.keySet()) {
            if ("model".equals(key) || "messages".equals(key) || "tools".equals(key)
                    || "stream".equals(key) || "max_tokens".equals(key) || "temperature".equals(key)
                    || "tool_choice".equals(key) || "response_format".equals(key))
                throw new IOException("思考参数不能覆盖请求字段：" + key);
        }
        return values;
    }
}
