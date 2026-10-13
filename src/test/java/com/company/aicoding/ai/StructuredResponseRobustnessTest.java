package com.company.aicoding.ai;

import com.company.aicoding.agent.AgentAction;
import com.company.aicoding.config.AppConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.After;
import org.junit.Test;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class StructuredResponseRobustnessTest {
    private HttpServer server;
    private final ObjectMapper mapper = new ObjectMapper();

    @After public void stop() { if (server != null) server.stop(0); }

    @Test public void reportsServiceOutputLimitInsteadOfCallingItInvalidJson() throws Exception {
        start((call, request) -> response("{\"action\":\"finish\",\"message\":\"未完成", "length"));
        try {
            client().chat("复杂问题", Collections.emptyList(), "");
            fail("truncated output accepted");
        } catch (ModelOutputTruncatedException expected) {
            assertEquals("length", expected.getFinishReason());
            assertTrue(expected.getMessage().contains("输出 Token 上限"));
        }
    }

    @Test public void databaseActionRetriesCompactlyAfterIncompleteJson() throws Exception {
        final AtomicReference<String> retryRequest = new AtomicReference<String>();
        start((call, request) -> {
            if (call == 1) return response("{\"action\":\"finish\",\"message\":\"表1、表2、表3", "stop");
            retryRequest.set(request);
            return response("{\"action\":\"finish\",\"message\":\"共三张相关表。\"}", "stop");
        });
        AgentAction action = client().decideDatabaseAgentAction("找相关表", "", "已找到若干表");
        assertEquals("finish", action.getAction());
        assertEquals("共三张相关表。", action.getMessage());
        JsonNode request = mapper.readTree(retryRequest.get());
        assertEquals(4096, request.get("max_tokens").asInt());
        assertTrue(retryRequest.get().contains("压缩内容并重新输出"));
        assertTrue(retryRequest.get().contains("禁止在 message 中抄录表名清单"));
    }

    @Test public void nativeDatabaseAnswerAtTokenLimitFallsBackToCompactJsonProtocol() throws Exception {
        final AtomicReference<String> secondRequest = new AtomicReference<String>();
        start((call, request) -> {
            if (call == 1) return response("一段没有说完的长回答", "length");
            secondRequest.set(request);
            return response("{\"action\":\"finish\",\"message\":\"压缩后的完整回答\"}", "stop");
        });
        OpenAiCompatibleClient client = client();
        OpenAiCompatibleClient.AgentSession session = client.startDatabaseAgentSession("复杂统计", "");
        AgentAction action = client.decideDatabaseAgentAction(session, "复杂统计", "", "已有查询证据");
        assertEquals("压缩后的完整回答", action.getMessage());
        assertNotNull(secondRequest.get());
        assertFalse(secondRequest.get().contains("\"tools\""));
        assertTrue(secondRequest.get().contains("只输出一个紧凑 JSON action"));
    }

    @Test public void acceptsCommonLiteralNewlineInsideModelActionString() throws Exception {
        start((call, request) -> response("{\"action\":\"finish\",\"message\":\"第一行\n第二行\"}", "stop"));
        AgentAction action = client().decideDatabaseAgentAction("总结", "", "已有真实结果");
        assertEquals("第一行\n第二行", action.getMessage());
    }

    @Test public void invalidJsonSaysLogExcerptIsNotContextTruncation() throws Exception {
        java.lang.reflect.Method method = OpenAiCompatibleClient.class.getDeclaredMethod("extractJson", String.class);
        method.setAccessible(true);
        char[] chars = new char[1500]; Arrays.fill(chars, 'x');
        try {
            method.invoke(client(9), "{\"action\":\"finish\",\"message\":\"" + new String(chars));
            fail("invalid JSON accepted");
        } catch (java.lang.reflect.InvocationTargetException expected) {
            String message = expected.getCause().getMessage();
            assertTrue(message.contains("错误诊断摘要"));
            assertTrue(message.contains("不表示输入上下文被截断"));
        }
    }

    private interface Reply { byte[] body(int call, String request) throws Exception; }

    private void start(final Reply reply) throws Exception {
        final AtomicInteger calls = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            try {
                String request = read(exchange.getRequestBody());
                byte[] body = reply.body(calls.incrementAndGet(), request);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            } catch (Exception error) {
                byte[] body = error.toString().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(500, body.length);
                exchange.getResponseBody().write(body);
            } finally { exchange.close(); }
        });
        server.start();
    }

    private byte[] response(String content, String finishReason) throws Exception {
        Map<String, Object> message = new LinkedHashMap<String, Object>();
        message.put("content", content);
        Map<String, Object> choice = new LinkedHashMap<String, Object>();
        choice.put("message", message); choice.put("finish_reason", finishReason);
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("choices", Collections.singletonList(choice));
        return mapper.writeValueAsBytes(root);
    }

    private OpenAiCompatibleClient client() {
        return client(server.getAddress().getPort());
    }

    private OpenAiCompatibleClient client(int port) {
        return new OpenAiCompatibleClient(new AppConfig("http://127.0.0.1:" + port + "/v1",
                "", "Qwen/Qwen3.8-27B", 10, .2, 8192, true, 200000, 800000));
    }

    private static String read(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096]; int count;
        while ((count = input.read(buffer)) >= 0) output.write(buffer, 0, count);
        return new String(output.toByteArray(), StandardCharsets.UTF_8);
    }
}
