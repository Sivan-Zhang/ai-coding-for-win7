package com.company.aicoding.ai;

import com.company.aicoding.agent.AgentAction;
import com.company.aicoding.agent.AgentIntent;
import com.company.aicoding.config.AppConfig;
import com.company.aicoding.database.DatabaseSqlPlan;
import com.company.aicoding.model.AiChangeResponse;
import com.company.aicoding.model.SelectedFile;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.After;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OpenAiCompatibleClientTest {
    private HttpServer server;

    @After
    public void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    public void parsesOpenAiCompatibleResponseContent() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String content = "{\"summary\":\"ok\",\"changes\":[{\"path\":\"src/Demo.java\",\"newContent\":\"class Demo { int x; }\"}]}";
                String response = "{\"choices\":[{\"message\":{\"content\":\"prefix "
                        + escapeJson(content)
                        + " suffix\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(config);

        SelectedFile selectedFile = new SelectedFile(new File("Demo.java"), "src/Demo.java", "class Demo {}");
        AiChangeResponse response = client.generateChanges("add field", Arrays.asList(selectedFile));

        assertEquals("ok", response.getSummary());
        assertEquals(1, response.getChanges().size());
        assertEquals("src/Demo.java", response.getChanges().get(0).getPath());
        assertEquals("class Demo { int x; }", response.getChanges().get(0).getNewContent());
        assertTrue(requestBody.get().contains("\"model\":\"Qwen3-32B\""));
        assertTrue(requestBody.get().contains("\"max_tokens\":4096"));
        assertTrue(requestBody.get().contains("\"chat_template_kwargs\":{\"enable_thinking\":false}"));
        assertTrue(requestBody.get().contains("src/Demo.java"));
        assertTrue(requestBody.get().contains("status: existing"));
        assertTrue(requestBody.get().contains("add field"));
        assertTrue(requestBody.get().contains("changes 不能为空"));
    }

    @Test
    public void normalizesSingleFileChangeWithoutOuterWrapper() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String content = "{\"path\":\"index.html\",\"edits\":[{\"oldText\":\"old\",\"newText\":\"new\"}]}";
                String response = "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(content) + "\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        AiChangeResponse response = new OpenAiCompatibleClient(config).generateChanges("modify",
                Arrays.asList(new SelectedFile(new File("index.html"), "index.html", "old")));

        assertEquals(1, response.getChanges().size());
        assertEquals("index.html", response.getChanges().get(0).getPath());
        assertEquals("old", response.getChanges().get(0).getEdits().get(0).getOldText());
    }

    @Test
    public void mergesConsecutiveSingleFileChangesWithoutOuterWrapper() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String content = "{\"path\":\"index.html\",\"newContent\":\"<h1>Game</h1>\"}"
                        + "{\"path\":\"style.css\",\"newContent\":\"body { margin: 0; }\"}";
                String response = "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(content) + "\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        AiChangeResponse response = new OpenAiCompatibleClient(config).generateChanges("modify",
                Arrays.asList(new SelectedFile(new File("index.html"), "index.html", "")));

        assertEquals(2, response.getChanges().size());
        assertEquals("index.html", response.getChanges().get(0).getPath());
        assertEquals("style.css", response.getChanges().get(1).getPath());
    }

    @Test
    public void includesConversationContextWhenProvided() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String content = "{\"summary\":\"ok\",\"changes\":[]}";
                String response = "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(content) + "\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(config);

        SelectedFile selectedFile = new SelectedFile(new File("Demo.java"), "src/Demo.java", "class Demo {}");
        client.generateChanges("continue", Arrays.asList(selectedFile), "用户之前要求增加参数校验");

        assertTrue(requestBody.get().contains("用户之前要求增加参数校验"));
        assertTrue(requestBody.get().contains("当前项目历史对话摘要"));
    }

    @Test
    public void boundsCompleteRequestWhenSeveralLargeFilesAreSelected() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = "{\"choices\":[{\"message\":{\"content\":\"{\\\"summary\\\":\\\"ok\\\",\\\"changes\\\":[]}\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        StringBuilder large = new StringBuilder();
        for (int i = 0; i < 60000; i++) {
            large.append((char) ('a' + (i % 26)));
        }
        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L,
                false, "", "", "", "", "", "", 200, 30, 6, 10000).withContextBudget(12288,12288,false);
        new OpenAiCompatibleClient(config).generateChanges("只改一个小功能", Arrays.asList(
                new SelectedFile(new File("One.java"), "One.java", large.toString()),
                new SelectedFile(new File("Two.java"), "Two.java", large.toString()),
                new SelectedFile(new File("Three.java"), "Three.java", large.toString())));

        assertTrue(requestBody.get().length() < 60000);
        assertTrue(requestBody.get().contains("上下文摘录已压缩"));
    }

    @Test
    public void includesConfiguredWordNamingConventionsBeforeGeneratingChanges() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String content = "{\"summary\":\"ok\",\"changes\":[{\"path\":\"Demo.java\",\"newContent\":\"class Demo {}\"}]}";
                byte[] bytes = ("{\"choices\":[{\"message\":{\"content\":\""
                        + escapeJson(content) + "\"}}]}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        File conventions = File.createTempFile("coding-conventions", ".docx");
        try {
            writeDocx(conventions, "Field names must use lowerCamelCase, for example customerId.");
            int port = server.getAddress().getPort();
            AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                    30, 0.2d, 4096, true, 200000L, 800000L,
                    false, "", "", "", "", "", "", 200, 30,
                    6, 30000, conventions.getCanonicalPath());

            new OpenAiCompatibleClient(config).generateChanges("add field",
                    Arrays.asList(new SelectedFile(new File("Demo.java"), "Demo.java", "class Demo {}")));

            assertTrue(requestBody.get().contains("NAMING CONVENTIONS START"));
            assertTrue(requestBody.get().contains("customerId"));
            assertTrue(requestBody.get().contains("不得把它作为待修改文件"));
        } finally {
            conventions.delete();
        }
    }

    @Test
    public void testsConnectionWithOpenAiCompatibleResponse() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = "{\"choices\":[{\"message\":{\"content\":\"OK\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "token", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(config);

        assertEquals("OK", client.testConnection());
        assertTrue(requestBody.get().contains("\"model\":\"Qwen3-32B\""));
        assertTrue(requestBody.get().contains("Reply with OK."));
    }

    @Test
    public void acceptsTextPartsInMessageContent() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String response = "{\"choices\":[{\"message\":{\"content\":["
                        + "{\"type\":\"text\",\"text\":\"OK\"}"
                        + "]}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        assertEquals("OK", new OpenAiCompatibleClient(config).testConnection());
    }

    @Test
    public void acceptsReasoningOnlyResponseAsConnectionSuccess() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String response = "{\"choices\":[{\"message\":{\"reasoning_content\":\"thinking\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        assertTrue(new OpenAiCompatibleClient(config).testConnection().contains("连接成功"));
    }

    @Test
    public void retriesAgentDecisionWhenModelEchoesToolOutput() throws Exception {
        final AtomicInteger calls = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String response;
                if (calls.incrementAndGet() == 1) {
                    response = "tool output: class AgentAction { private String action; }";
                } else {
                    response = "{\"choices\":[{\"message\":{\"content\":\"{\\\"action\\\":\\\"finish\\\",\\\"message\\\":\\\"done\\\"}\"}}]}";
                }
                String json = calls.get() == 1
                        ? "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(response) + "\"}}]}"
                        : response;
                byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        AgentAction action = new OpenAiCompatibleClient(config).decideAgentAction(
                "了解项目", "", "--- turn 1 action=readFiles ---\nclass AgentAction {}");

        assertEquals("finish", action.getAction());
        assertEquals("done", action.getMessage());
        assertEquals(2, calls.get());
    }

    @Test
    public void summarizesDatabaseRowsAsDirectAnswer() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = "{\"choices\":[{\"message\":{\"content\":\"张三今年还剩 9 天年假。\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        String answer = new OpenAiCompatibleClient(config).summarizeDatabaseResult(
                "张三今年还剩多少天年假？",
                "SELECT annual_leave_total - annual_leave_used FROM employee_leave",
                "结果行数：1\n第 1 行：annual_leave_total - annual_leave_used=9",
                "");

        assertEquals("张三今年还剩 9 天年假。", answer);
        assertTrue(requestBody.get().contains("数据库原始结果"));
        assertTrue(requestBody.get().contains("不要只回答"));
    }

    @Test
    public void databasePlannerChoosesIntentBeforeGeneratingSqlAndAllowsConfirmedDdl() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = "{\"choices\":[{\"message\":{\"content\":"
                        + "\"{\\\"action\\\":\\\"test_connection\\\",\\\"sql\\\":\\\"\\\","
                        + "\\\"response\\\":\\\"\\\",\\\"reason\\\":\\\"用户要求测试连接\\\"}\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        DatabaseSqlPlan plan = new OpenAiCompatibleClient(config).generateDatabaseSql(
                "测试一下连接状态", "[数据库结构为空]", "", "DM DBMS 8.1.5.60");

        assertEquals(DatabaseSqlPlan.ACTION_TEST_CONNECTION, plan.getAction());
        assertTrue(requestBody.get().contains("test_connection"));
        assertTrue(requestBody.get().contains("CREATE TABLE"));
        assertTrue(requestBody.get().contains("DM DBMS 8.1.5.60"));
    }

    @Test
    public void chatsWithOptionalContext() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = "{\"choices\":[{\"message\":{\"content\":\"可以这样设计。\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        String answer = new OpenAiCompatibleClient(config).chat("解释登录流程",
                Arrays.asList(new SelectedFile(new File("Login.java"), "src/Login.java", "class Login {}")),
                "之前讨论过登录接口");

        assertEquals("可以这样设计。", answer);
        assertTrue(requestBody.get().contains("解释登录流程"));
        assertTrue(requestBody.get().contains("src/Login.java"));
    }

    @Test
    public void sendsImagePartsForVisionChatModels() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = "{\"choices\":[{\"message\":{\"content\":\"看到了图片。\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        File image = File.createTempFile("screen", ".png");
        image.deleteOnExit();
        Files.write(image.toPath(), new byte[]{1, 2, 3, 4});

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen2.5-VL-7B-Instruct",
                30, 0.2d, 4096, true, 200000L, 800000L);
        String answer = new OpenAiCompatibleClient(config).chat("看看图片",
                Arrays.asList(new SelectedFile(image, "临时附件/screen.png", "[Image attachment]",
                        "UTF-8", false, false, true)),
                "");

        assertEquals("看到了图片。", answer);
        assertTrue(requestBody.get().contains("\"type\":\"image_url\""));
        assertTrue(requestBody.get().contains("data:image/png;base64,"));
    }

    @Test
    public void sendsImagePartsWithoutModelNameHeuristics() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = "{\"choices\":[{\"message\":{\"content\":\"只能看到元信息。\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        File image = File.createTempFile("screen", ".png");
        image.deleteOnExit();
        Files.write(image.toPath(), new byte[]{1, 2, 3, 4});

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        String answer = new OpenAiCompatibleClient(config).chat("看看图片",
                Arrays.asList(new SelectedFile(image, "临时附件/screen.png", "[Image attachment]",
                        "UTF-8", false, false, true)),
                "");

        assertEquals("只能看到元信息。", answer);
        assertTrue(requestBody.get().contains("\"type\":\"image_url\""));
        assertTrue(requestBody.get().contains("data:image/png;base64,AQIDBA=="));
    }

    @Test
    public void sendsPdfPagesAsImagesForVisionChatModels() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = "{\"choices\":[{\"message\":{\"content\":\"看到了PDF。\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        File pdf = File.createTempFile("note", ".pdf");
        pdf.deleteOnExit();
        writePdf(pdf, "hello pdf");

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen2.5-VL-7B-Instruct",
                30, 0.2d, 4096, true, 200000L, 800000L);
        String answer = new OpenAiCompatibleClient(config).chat("看看PDF",
                Arrays.asList(new SelectedFile(pdf, "临时附件/note.pdf", "[PDF text extracted]\nhello pdf",
                        "UTF-8", false, false, true)),
                "");

        assertEquals("看到了PDF。", answer);
        assertTrue(requestBody.get().contains("\"type\":\"image_url\""));
        assertTrue(requestBody.get().contains("data:image/png;base64,"));
    }

    @Test
    public void streamsChatDeltas() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = ""
                        + "data: {\"choices\":[{\"delta\":{\"content\":\"你\"}}]}\n\n"
                        + "data: {\"choices\":[{\"delta\":{\"content\":\"好\"}}]}\n\n"
                        + "data: [DONE]\n\n";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "text/event-stream; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        final StringBuilder chunks = new StringBuilder();
        String answer = new OpenAiCompatibleClient(config).chatStream("打招呼",
                Arrays.<SelectedFile>asList(), "",
                new OpenAiCompatibleClient.StreamListener() {
                    @Override
                    public void onDelta(String delta) {
                        chunks.append(delta);
                    }
                });

        assertEquals("你好", answer);
        assertEquals("你好", chunks.toString());
        assertTrue(requestBody.get().contains("\"stream\":true"));
    }

    @Test
    public void streamsAndParsesStructuredFileChanges() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String first = "{\"summary\":\"streamed\",\"changes\":[";
                String second = "{\"path\":\"Demo.java\",\"newContent\":\"class Demo { int x; }\"}]}";
                String response = "data: {\"choices\":[{\"delta\":{\"content\":\""
                        + escapeJson(first) + "\"}}]}\n\n"
                        + "data: {\"choices\":[{\"delta\":{\"content\":\""
                        + escapeJson(second) + "\"}}]}\n\n"
                        + "data: [DONE]\n\n";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "text/event-stream; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        final StringBuilder chunks = new StringBuilder();
        AiChangeResponse result = new OpenAiCompatibleClient(config).generateChangesStream("modify",
                Arrays.asList(new SelectedFile(new File("Demo.java"), "Demo.java", "class Demo {}")), "",
                new OpenAiCompatibleClient.StreamListener() {
                    @Override
                    public void onDelta(String delta) {
                        chunks.append(delta);
                    }
                });

        assertEquals("streamed", result.getSummary());
        assertEquals(1, result.getChanges().size());
        assertEquals("Demo.java", result.getChanges().get(0).getPath());
        assertTrue(chunks.toString().contains("newContent"));
        assertTrue(requestBody.get().contains("\"stream\":true"));
    }

    @Test
    public void repairsTruncatedStructuredStreamWithNonStreamJsonResponse() throws Exception {
        final AtomicInteger requestCount = new AtomicInteger();
        final AtomicReference<String> repairRequest = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String request = read(exchange.getRequestBody());
                int requestNumber = requestCount.incrementAndGet();
                String response;
                if (requestNumber == 1) {
                    String partial = "{\"summary\":\"partial\",\"changes\":[{\"path\":\"Demo.java\",";
                    response = "data: {\"choices\":[{\"delta\":{\"content\":\""
                            + escapeJson(partial) + "\"}}]}\n\n"
                            + "data: [DONE]\n\n";
                    exchange.getResponseHeaders().add("Content-Type", "text/event-stream; charset=utf-8");
                } else {
                    repairRequest.set(request);
                    String content = "{\"summary\":\"repaired\",\"changes\":[{\"path\":\"Demo.java\","
                            + "\"edits\":[{\"oldText\":\"class Demo {}\",\"newText\":\"class Demo { int x; }\"}]}]}";
                    response = "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(content) + "\"}}]}";
                    exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                }
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        final AtomicInteger retries = new AtomicInteger();
        AiChangeResponse result = new OpenAiCompatibleClient(config).generateChangesStream("modify",
                Arrays.asList(new SelectedFile(new File("Demo.java"), "Demo.java", "class Demo {}")), "",
                new OpenAiCompatibleClient.StreamListener() {
                    @Override
                    public void onDelta(String delta) {
                        // Stream content is intentionally not used by this test.
                    }

                    @Override
                    public void onStructuredRetry() {
                        retries.incrementAndGet();
                    }
                });

        assertEquals(2, requestCount.get());
        assertEquals(1, retries.get());
        assertEquals("repaired", result.getSummary());
        assertEquals(1, result.getChanges().size());
        assertTrue(repairRequest.get().contains("\"stream\":false"));
        assertTrue(repairRequest.get().contains("客户端已丢弃该结果"));
    }

    @Test
    public void fallsBackWhenStreamHasNoVisibleContent() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String body = read(exchange.getRequestBody());
                requestBody.set(body);
                String response;
                if (body.contains("\"stream\":true")) {
                    response = "data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"internal\"}}]}\n\n"
                            + "data: [DONE]\n\n";
                    exchange.getResponseHeaders().add("Content-Type", "text/event-stream; charset=utf-8");
                } else {
                    response = "{\"choices\":[{\"message\":{\"content\":\"普通响应已返回\"}}]}";
                    exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                }
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        final StringBuilder chunks = new StringBuilder();
        String answer = new OpenAiCompatibleClient(config).chatStream("请回答",
                Arrays.<SelectedFile>asList(), "",
                new OpenAiCompatibleClient.StreamListener() {
                    @Override
                    public void onDelta(String delta) {
                        chunks.append(delta);
                    }
                });

        assertEquals("普通响应已返回", answer);
        assertEquals("普通响应已返回", chunks.toString());
        assertTrue(requestBody.get().contains("\"stream\":false"));
    }

    @Test
    public void parsesSearchQuerySuggestions() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String content = "{\"queries\":[\"LoginController\",\"login\"]}";
                String response = "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(content) + "\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        assertEquals(Arrays.asList("LoginController", "login"),
                new OpenAiCompatibleClient(config).suggestSearchQueries("修复登录", ""));
    }

    @Test
    public void parsesAgentActionDecision() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String content = "{\"action\":\"readFiles\",\"paths\":[\"src/App.java\"]}";
                String response = "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(content) + "\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        AgentAction action = new OpenAiCompatibleClient(config)
                .decideAgentAction("understand project", "previous chat", "tree output");

        assertEquals("readFiles", action.getAction());
        assertEquals(Arrays.asList("src/App.java"), action.getPaths());
        assertTrue(requestBody.get().contains("projectSummary"));
        assertTrue(requestBody.get().contains("listProjectTree"));
        assertTrue(requestBody.get().contains("fileOutline"));
        assertTrue(requestBody.get().contains("readSymbol"));
        assertTrue(requestBody.get().contains("readAroundText"));
        assertTrue(requestBody.get().contains("searchText"));
        assertTrue(requestBody.get().contains("modifyFiles"));
        assertTrue(requestBody.get().contains("createFiles"));
        assertTrue(requestBody.get().contains("runCommand"));
        assertTrue(requestBody.get().contains("startCommand"));
        assertTrue(requestBody.get().contains("外部终端"));
        assertTrue(requestBody.get().contains("writeCommandInput"));
        assertTrue(requestBody.get().contains("startInteractiveCommand"));
        assertTrue(requestBody.get().contains("tree output"));
    }

    @Test
    public void usesNativeToolCallsAndReturnsToolResultsWithToolRole() throws Exception {
        final AtomicInteger calls = new AtomicInteger();
        final AtomicReference<String> secondRequest = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String request = read(exchange.getRequestBody());
                int call = calls.incrementAndGet();
                String response;
                if (call == 1) {
                    String arguments = escapeJson("{\"paths\":[\"src/App.java\"]}");
                    response = "{\"choices\":[{\"message\":{\"tool_calls\":[{\"id\":\"call_read_1\",\"type\":\"function\",\"function\":{\"name\":\"readFiles\",\"arguments\":\""
                            + arguments + "\"}}]}}]}";
                } else {
                    secondRequest.set(request);
                    response = "{\"choices\":[{\"message\":{\"content\":\"已读取 src/App.java。\"}}]}";
                }
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(config);
        OpenAiCompatibleClient.AgentSession session = client.startAgentSession("了解项目", "");

        AgentAction toolAction = client.decideAgentAction(session, "了解项目", "", "");
        assertEquals("readFiles", toolAction.getAction());
        assertEquals(Arrays.asList("src/App.java"), toolAction.getPaths());
        assertTrue(toolAction.isNativeToolCall());

        client.recordAgentToolResult(session, toolAction, "class App {}");
        AgentAction finish = client.decideAgentAction(session, "了解项目", "", "");
        assertEquals("finish", finish.getAction());
        assertEquals("已读取 src/App.java。", finish.getMessage());
        assertTrue(secondRequest.get().contains("\"role\":\"tool\""));
        assertTrue(secondRequest.get().contains("\"tool_call_id\":\"call_read_1\""));
    }

    @Test
    public void fallsBackToJsonAgentActionWhenToolCallsAreRejected() throws Exception {
        final AtomicInteger calls = new AtomicInteger();
        final AtomicReference<String> fallbackRequest = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                String request = read(exchange.getRequestBody());
                int call = calls.incrementAndGet();
                if (call == 1) {
                    byte[] bytes = "{\"error\":{\"message\":\"tool_call_parser is not enabled\"}}"
                            .getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                    exchange.sendResponseHeaders(400, bytes.length);
                    OutputStream outputStream = exchange.getResponseBody();
                    try {
                        outputStream.write(bytes);
                    } finally {
                        outputStream.close();
                    }
                    return;
                }
                fallbackRequest.set(request);
                String content = "{\"action\":\"projectSummary\"}";
                String response = "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(content) + "\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(config);
        AgentAction action = client.decideAgentAction(client.startAgentSession("了解项目", ""),
                "了解项目", "", "当前没有工具观察结果。");

        assertEquals(2, calls.get());
        assertEquals("projectSummary", action.getAction());
        assertFalse(action.isNativeToolCall());
        assertFalse(fallbackRequest.get().contains("\"tools\""));
    }

    @Test
    public void summarizesAgentObservationsWithoutJson() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String response = "{\"choices\":[{\"message\":{\"content\":\"Project has a src directory and App.java.\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        String answer = new OpenAiCompatibleClient(config)
                .summarizeAgentObservations("understand project", "", "[D] src\n[F] src/App.java");

        assertEquals("Project has a src directory and App.java.", answer);
        assertTrue(requestBody.get().contains("Please give the final answer now."));
        assertTrue(requestBody.get().contains("src/App.java"));
    }

    @Test
    public void parsesAgentIntentClassification() throws Exception {
        final AtomicReference<String> requestBody = new AtomicReference<String>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String content = "{\"intent\":\"modify\",\"reason\":\"user asks to edit a file\",\"targetHints\":[\"2048.html\"],\"needsFileContent\":true}";
                String response = "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(content) + "\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        AppConfig config = new AppConfig("http://127.0.0.1:" + port + "/v1", "", "Qwen3-32B",
                30, 0.2d, 4096, true, 200000L, 800000L);
        AgentIntent intent = new OpenAiCompatibleClient(config)
                .classifyAgentIntent("请在2048.html里写一个2048小游戏", "");

        assertEquals("modify", intent.getIntent());
        assertEquals(Arrays.asList("2048.html"), intent.getTargetHints());
        assertTrue(intent.isNeedsFileContent());
        assertTrue(requestBody.get().contains("intent 只能是 chat"));
        assertTrue(requestBody.get().contains("execute"));
        assertTrue(requestBody.get().contains("targetHints"));
    }

    private String read(InputStream inputStream) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int length;
        while ((length = inputStream.read(buffer)) >= 0) {
            outputStream.write(buffer, 0, length);
        }
        return new String(outputStream.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static void writePdf(File file, String text) throws IOException {
        PDDocument document = new PDDocument();
        try {
            PDPage page = new PDPage();
            document.addPage(page);
            PDPageContentStream contentStream = new PDPageContentStream(document, page);
            try {
                contentStream.beginText();
                contentStream.setFont(PDType1Font.HELVETICA, 12);
                contentStream.newLineAtOffset(50, 700);
                contentStream.showText(text);
                contentStream.endText();
            } finally {
                contentStream.close();
            }
            document.save(file);
        } finally {
            document.close();
        }
    }

    private static void writeDocx(File file, String text) throws IOException {
        XWPFDocument document = new XWPFDocument();
        try {
            document.createParagraph().createRun().setText(text);
            OutputStream output = Files.newOutputStream(file.toPath());
            try {
                document.write(output);
            } finally {
                output.close();
            }
        } finally {
            document.close();
        }
    }
}
