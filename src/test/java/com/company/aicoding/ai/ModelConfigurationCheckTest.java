package com.company.aicoding.ai;

import com.company.aicoding.config.AppConfig;
import org.junit.Test;
import static org.junit.Assert.*;

public class ModelConfigurationCheckTest {
    @Test public void contextAndOutputErrorsAreNotConfigurationFailures() {
        assertNull(ModelConfigurationCheck.failureHint(new java.io.IOException("请核对模型窗口，超过上下文预算")));
        assertNull(ModelConfigurationCheck.failureHint(new java.io.IOException("模型输出达到 Token 上限")));
    }
    private AppConfig config(String url, String model) {
        return new AppConfig(url, "", model, 120, .2, 8192, true, 200000, 800000);
    }
    @Test public void blocksMissingModelOrMalformedAddress() {
        assertNotNull(ModelConfigurationCheck.problem(config("", "Qwen")));
        assertNotNull(ModelConfigurationCheck.problem(config("http://localhost/v1", "")));
        assertNotNull(ModelConfigurationCheck.problem(config("localhost/v1", "Qwen")));
        assertNotNull(ModelConfigurationCheck.problem(config("file:///tmp/a", "Qwen")));
    }
    @Test public void allowsPrivateServicesWithoutApiKeys() {
        assertNull(ModelConfigurationCheck.problem(config("http://20.14.3.131:12000/v1", "Qwen3.8-27B")));
    }
    @Test public void distinguishesAuthenticationFromBusyAndConnectionFailures() {
        assertTrue(ModelConfigurationCheck.failureHint(new ModelServiceException(401, "secret diagnostic")).contains("API Key"));
        assertFalse(ModelConfigurationCheck.failureHint(new ModelServiceException(401, "secret diagnostic")).contains("secret"));
        assertTrue(ModelConfigurationCheck.failureHint(new ModelServiceException(429, "")).contains("限流"));
        assertTrue(ModelConfigurationCheck.failureHint(new ModelServiceException(503, "")).contains("管理员"));
        assertTrue(ModelConfigurationCheck.failureHint(new ModelServiceException(400,
                "maximum context length exceeded: too many tokens")).contains("上下文窗口"));
        assertTrue(ModelConfigurationCheck.failureHint(new java.net.ConnectException()).contains("端口"));
        assertTrue(ModelConfigurationCheck.failureHint(new java.net.SocketTimeoutException()).contains("推理较慢"));
        assertNull(ModelConfigurationCheck.failureHint(new java.sql.SQLException("no table")));
    }
}
