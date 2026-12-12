package com.company.aicoding.account;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ModelGatewayIdentity {
    private ModelGatewayIdentity(){}

    public static Map<String,String> headersFor(String path) throws IOException {
        Map<String,String> headers=new LinkedHashMap<>();
        if(!path.endsWith("/gateway/chat/v1/chat/completions") &&
                !path.endsWith("/gateway/embedding/v1/embeddings") &&
                !path.endsWith("/gateway/rerank/v1/rerank") &&
                !path.endsWith("/gateway/rerank/v1/score"))return headers;
        AccountClient.Session account=UsageTracker.session();
        if(account==null || account.guest || account.employeeNumber.isEmpty())
            throw new IOException("请先使用工号登录东曜·灵犀，再调用内网模型网关。");
        headers.put("X-AI-App-Id","jm-system");
        headers.put("X-AI-Agent-Id","ZM-Agent");
        headers.put("X-AI-User-Account",account.employeeNumber);
        return headers;
    }
}
