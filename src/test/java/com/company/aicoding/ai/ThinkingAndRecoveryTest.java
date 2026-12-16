package com.company.aicoding.ai;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.model.SelectedFile;
import com.company.aicoding.model.AiChangeResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class ThinkingAndRecoveryTest {
    @Test public void repairsModelWindowsPathWithoutChangingFileBody()throws Exception {
        String path="src"+'\\'+"new"+'\\'+"test.java";
        AppConfig config=serve(n->reply("{\"summary\":\"修改完成\",\"changes\":[{\"path\":\""+path+"\",\"newContent\":\"line\\nnext\"}]}","stop"));
        AiChangeResponse result=new OpenAiCompatibleClient(config).generateChanges("修改文件",Collections.singletonList(new SelectedFile(new File(temp.getRoot(),"src/new/test.java"),"src/new/test.java","old")));
        assertEquals("src/new/test.java",result.getChanges().get(0).getPath());assertEquals("line\nnext",result.getChanges().get(0).getNewContent());
    }
    @Test public void nativeFinishToolStreamsOnlyFinalMessage() throws Exception {
        AppConfig config = serve(n -> "data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"id\":\"final-1\",\"function\":{\"name\":\"finish\",\"arguments\":\"{\\\"message\\\":\\\"回答\\\"}\"}}]},\"finish_reason\":\"tool_calls\"}]}\n\n"
                + "data: [DONE]\n\n");
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(config);
        List<String> previews = new ArrayList<>();
        client.setResponsePreviewListener((text, chars) -> previews.add(text));
        java.lang.reflect.Method post = OpenAiCompatibleClient.class.getDeclaredMethod("postChatCompletions", String.class);
        post.setAccessible(true);
        post.invoke(client, "{\"model\":\"Qwen3\",\"messages\":[{\"role\":\"user\",\"content\":\"你好\"}]}");
        assertTrue(previews.contains("回答"));
        assertFalse(previews.stream().anyMatch(text -> text.contains("tool_calls")));
    }
    @Test public void responsePreviewStreamsEvenWithThinkingDisabled() throws Exception {
        AppConfig config = serve(n -> "data: {\"choices\":[{\"delta\":{\"content\":\"你好\"}}]}\n\n"
                + "data: {\"choices\":[{\"delta\":{\"content\":\"世界\"},\"finish_reason\":\"stop\"}]}\n\n"
                + "data: [DONE]\n\n");
        List<String> previews = new ArrayList<>();
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(config.withThinking(false,"qwen",null));
        client.setResponsePreviewListener((text, chars) -> previews.add(text));
        assertEquals("你好世界", client.chat("你好", Collections.<SelectedFile>emptyList(), ""));
        assertTrue(requests.get(0).path("stream").asBoolean());
        assertTrue(previews.contains("你好世界"));
    }
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private HttpServer server;
    private final ObjectMapper json = new ObjectMapper();
    private final List<JsonNode> requests = new ArrayList<JsonNode>();
    interface Reply { String response(int request) throws Exception; }
    private AppConfig serve(Reply reply) throws Exception {
        AtomicInteger count = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            try {
                requests.add(json.readTree(exchange.getRequestBody()));
                String payload=reply.response(count.incrementAndGet());
                if(payload.startsWith("data:"))exchange.getResponseHeaders().add("Content-Type","text/event-stream");
                byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (Exception ex) { throw new IOException(ex); }
            finally { exchange.close(); }
        });
        server.start();
        return new AppConfig("http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "", "Qwen3", 10,
                .2, 8192, false, 200000, 800000);
    }
    private String reply(String content, String finish) throws Exception {
        return "{\"choices\":[{\"finish_reason\":" + json.writeValueAsString(finish)
                + ",\"message\":{\"content\":" + json.writeValueAsString(content) + "}}]}";
    }
    @After public void stop() { if (server != null) server.stop(0); }

    @Test public void structuredRequestRespectsEnabledQwenAndExplicitOff() throws Exception {
        AppConfig config = serve(n -> reply("{\"changes\":[{\"path\":\"demo.txt\",\"newContent\":\"ok\"}]}", "stop"));
        List<SelectedFile> files = Collections.singletonList(new SelectedFile(new File(temp.getRoot(), "demo.txt"), "demo.txt", "old"));
        new OpenAiCompatibleClient(config.withThinking(true, "qwen", null)).generateChanges("修改", files);
        new OpenAiCompatibleClient(config.withThinking(false, "qwen", null)).generateChanges("修改", files);
        assertTrue(requests.get(0).path("chat_template_kwargs").path("enable_thinking").asBoolean());
        assertFalse(requests.get(1).path("chat_template_kwargs").path("enable_thinking").asBoolean());
    }
    @Test public void flatThinkingFormatDoesNotSendQwenParameter() throws Exception {
        AppConfig config = serve(n -> reply("你好", "stop"));
        new OpenAiCompatibleClient(config.withThinking(true, "flat", null)).chat("你好", Collections.<SelectedFile>emptyList(), "");
        assertTrue(requests.get(0).path("enable_thinking").asBoolean());
        assertFalse(requests.get(0).has("chat_template_kwargs"));
    }
    @Test public void customThinkingValidatesBothStatesAndRejectsRequestOverride() throws Exception {
        String template = "{\"extra_options\":{\"thinking\":${enabled}}}";
        assertTrue((Boolean)((Map<?,?>)ThinkingOptions.parameters("custom", template, true).get("extra_options")).get("thinking"));
        assertFalse((Boolean)((Map<?,?>)ThinkingOptions.parameters("custom", template, false).get("extra_options")).get("thinking"));
        for (String invalid : Arrays.asList("{\"messages\":[],\"enabled\":${enabled}}", "{\"enabled\":true}", "[]")) {
            try { ThinkingOptions.parameters("custom", invalid, true); fail("Unsafe template accepted"); }
            catch (IOException expected) { }
        }
    }
    @Test public void configurationPersistsThinkingAndTemplateUpdateKeepsIt() throws Exception {
        AppConfig defaults = AppConfig.load(new File(temp.getRoot(), "missing.properties"));
        assertFalse(defaults.isThinkingEnabled());
        assertEquals("qwen", defaults.getThinkingParameterFormat());
        AppConfig changed = defaults.withThinking(true, "custom", "{\"enabled\":${enabled}}")
                .withDigitalDonganTemplateSvnUrl("http://svn/new");
        File file = temp.newFile("saved.properties"); changed.save(file);
        AppConfig restored = AppConfig.load(file);
        assertTrue(restored.isThinkingEnabled());
        assertEquals("custom", restored.getThinkingParameterFormat());
        assertEquals("{\"enabled\":${enabled}}", restored.getThinkingCustomTemplate());
    }
    @Test public void truncatedJsonContinuesReceivedPrefixRatherThanRegenerating() throws Exception {
        AppConfig config = serve(n -> n == 1
                ? reply("{\"changes\":[{\"path\":\"demo.txt\",\"newContent\":\"第一段", "length")
                : reply("第二段\"}]}", "stop"));
        File target = new File(temp.getRoot(), "demo.txt");
        AiChangeResponse result = new OpenAiCompatibleClient(config).generateChanges("写文件",
                Collections.singletonList(new SelectedFile(target, "demo.txt", "")));
        assertEquals("第一段第二段", result.getChanges().get(0).getNewContent());
        assertEquals(2, requests.size());
        assertTrue(requests.get(1).path("messages").toString().contains("不要从头重写"));
        assertFalse(target.exists());
        assertTrue(new File(temp.getRoot(), ".codewise-drafts").list().length > 0);
    }
    @Test public void newFileMalformedJsonFallsBackToPlainTextEnvelopeBuiltLocally() throws Exception {
        AppConfig config = serve(n -> reply(n == 1 ? "这是正文，但没有JSON" : "完整正文", "stop"));
        File target = new File(temp.getRoot(), "demo.txt");
        AiChangeResponse result = new OpenAiCompatibleClient(config).generateChanges("创建文件",
                Collections.singletonList(new SelectedFile(target, "demo.txt", "", "UTF-8", false, true)));
        assertEquals("demo.txt", result.getChanges().get(0).getPath());
        assertEquals("完整正文", result.getChanges().get(0).getNewContent());
        assertEquals(2, requests.size());
        assertFalse(target.exists());
    }
    @Test public void failedContinuationPreservesReceivedContentWithoutApplyingIt() throws Exception {
        AppConfig config = serve(n -> reply(n == 1 ? "{\"changes\":[" : "无效接续", n == 1 ? "length" : "stop"));
        File target = new File(temp.getRoot(), "demo.txt");
        try {
            new OpenAiCompatibleClient(config).generateChanges("修改文件",
                    Collections.singletonList(new SelectedFile(target, "demo.txt", "old")));
            fail("Invalid continuation accepted");
        } catch (PartialOutputRecoveryException expected) { assertTrue(expected.getMessage().contains("已保留片段")); }
        File[] drafts = new File(temp.getRoot(), ".codewise-drafts").listFiles();
        assertEquals(1, drafts.length);
        assertEquals("{\"changes\":[无效接续", new String(Files.readAllBytes(drafts[0].toPath()), StandardCharsets.UTF_8));
        assertEquals(2, requests.size());
        assertFalse(target.exists());
    }
    @Test public void streamingLengthRetainsDeltaAndContinuesJson() throws Exception {
        AppConfig config = serve(n -> n == 1
                ? "data: {\"choices\":[{\"delta\":{\"content\":" + json.writeValueAsString("{\"changes\":[{\"path\":\"demo.txt\",\"newContent\":\"甲") + "}}]}\n\n"
                  + "data: {\"choices\":[{\"finish_reason\":\"length\",\"delta\":{\"content\":\"乙\"}}]}\n\n"
                : reply("丙\"}]}", "stop"));
        AiChangeResponse result = new OpenAiCompatibleClient(config).generateChangesStream("修改",
                Collections.singletonList(new SelectedFile(new File(temp.getRoot(), "demo.txt"), "demo.txt", "old")), "",
                new OpenAiCompatibleClient.StreamListener() { public void onDelta(String delta) { } });
        assertEquals("甲乙丙", result.getChanges().get(0).getNewContent());
        assertEquals(2, requests.size());
    }
    @Test public void streamsReasoningAndReassemblesNativeToolCallsWithoutSendingThoughtsBack() throws Exception {
        AppConfig config=serve(n->n==1
                ? "data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"先检查文件\",\"tool_calls\":[{\"index\":0,\"id\":\"call-1\",\"function\":{\"name\":\"readFiles\",\"arguments\":\"{\\\"paths\\\":\"}}]}}]}\n\n"
                  + "data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"再回答\",\"tool_calls\":[{\"index\":0,\"function\":{\"arguments\":\"[\\\"Demo.java\\\"]}\"}}]},\"finish_reason\":\"tool_calls\"}]}\n\n"
                  + "data: [DONE]\n\n"
                : reply("正式回答", "stop"));
        OpenAiCompatibleClient client=new OpenAiCompatibleClient(config);
        StringBuilder thoughts=new StringBuilder();client.setReasoningListener(thoughts::append);
        OpenAiCompatibleClient.AgentSession session=client.startAgentSession("分析文件", "");
        com.company.aicoding.agent.AgentAction action=client.decideAgentAction(session,"分析文件","","");
        assertEquals("readFiles",action.getAction());assertEquals(Collections.singletonList("Demo.java"),action.getPaths());
        assertTrue(thoughts.toString().contains("先检查文件再回答"));
        client.recordAgentToolResult(session,action,"真实文件结果");
        assertEquals("finish",client.decideAgentAction(session,"分析文件","","").getAction());
        assertTrue(requests.get(0).path("stream").asBoolean());
        assertFalse(requests.get(1).path("messages").toString().contains("先检查文件"));
    }
}
