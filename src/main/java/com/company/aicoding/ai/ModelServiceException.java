package com.company.aicoding.ai;

import java.io.IOException;

/** Preserves HTTP details for diagnostics while providing an actionable UI message. */
public class ModelServiceException extends IOException {
    private final int status;
    private final String responseBody;
    public ModelServiceException(int status, String body) {
        super("模型接口调用失败：" + status + " " + diagnosticBody(body));
        this.status = status;
        this.responseBody = body == null ? "" : body;
    }
    public String getUserHint() {
        if (status == 401 || status == 403) return "模型鉴权失败，请检查 API Key 及访问权限。";
        if (status == 404) return "模型接口或模型名称不存在，请检查服务地址和模型名称。";
        if (status == 400 || status == 413 || status == 422) {
            String lower = responseBody.toLowerCase(java.util.Locale.ENGLISH);
            if (lower.contains("context length") || lower.contains("context_length")
                    || lower.contains("maximum context") || lower.contains("too many tokens")
                    || lower.contains("prompt is too long") || lower.contains("input token")) {
                return "模型输入超过服务的上下文窗口。请减少勾选文件、附件或历史内容，或拆分问题；这与输出 JSON 格式错误不同。";
            }
            return "模型服务不接受当前请求，请检查模型名称、图片支持及服务参数；这不一定是网络问题。";
        }
        if (status == 429) return "模型服务限流或额度不足，请稍后重试或联系管理员。";
        if (status >= 500) return "模型服务暂时异常，请稍后重试或联系服务管理员。";
        return "模型请求失败（HTTP " + status + "），请检查模型服务配置。";
    }

    private static String diagnosticBody(String body) {
        String value = body == null ? "" : body.trim();
        return value.length() <= 2000 ? value : value.substring(0, 2000) + "...（仅错误响应摘要）";
    }
}
