package com.company.aicoding.ai;

import com.company.aicoding.config.AppConfig;
import java.net.URI;

public final class ModelConfigurationCheck {
    private ModelConfigurationCheck() { }
    public static String problem(AppConfig config) {
        if (config.getApiBaseUrl() == null || config.getApiBaseUrl().trim().isEmpty()) return "尚未配置模型服务地址。";
        if (config.getModel() == null || config.getModel().trim().isEmpty()) return "尚未配置模型名称。";
        try {
            URI uri = new URI(config.getApiBaseUrl().trim());
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null) return "模型服务地址无效，请填写完整的 http:// 或 https:// 地址。";
        } catch (Exception ex) { return "模型服务地址格式不正确。"; }
        // Private deployments may intentionally accept an empty API key.
        return null;
    }
    public static String failureHint(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.sql.SQLException) return null;
        }
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ModelServiceException) return ((ModelServiceException) cause).getUserHint();
            if (cause instanceof java.net.UnknownHostException) return "无法解析模型服务地址，请检查地址、网络或内网连接。";
            if (cause instanceof java.net.ConnectException || cause instanceof java.net.NoRouteToHostException) return "无法连接模型服务，请检查服务是否启动、地址和端口，以及内网连接。";
            if (cause instanceof java.net.SocketTimeoutException) return "等待模型服务超时，请检查网络和服务状态；也可能是模型繁忙或推理较慢。";
            if (cause instanceof javax.net.ssl.SSLException) return "模型服务 HTTPS 证书或连接异常，请联系服务管理员检查证书。";
        }
        return null;
    }
}
