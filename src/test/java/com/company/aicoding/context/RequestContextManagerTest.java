package com.company.aicoding.context;

import com.company.aicoding.config.AppConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;

public class RequestContextManagerTest {
    @Test public void semanticCompactionKeepsTheCurrentGoalAndRecentMessages() throws Exception {
        RequestContextManager manager = new RequestContextManager(config);
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        manager.setHistorySummarizer(history -> {
            calls.incrementAndGet();
            assertTrue(history.contains("旧资料"));
            assertFalse(history.contains("当前任务"));
            return "旧任务结论：已查到批次号";
        });
        String suffix = "\n\n最近对话：\n[用户] 保留最近消息\n\n用户当前目标：\n当前任务";
        String prompt = "项目对话滚动摘要：\n" + repeat("旧资料", 355) + suffix;
        Map<String, Object> ready = manager.prepare(request(Collections.singletonList(message("user", prompt))));
        String content = ((Map<?, ?>)((List<?>)ready.get("messages")).get(0)).get("content").toString();
        assertEquals(1, calls.get());
        assertTrue(content.contains("已查到批次号"));
        assertTrue(content.endsWith(suffix));
        assertTrue(manager.getUsage().before > manager.getUsage().used);
    }
    @Test public void compactsAbove85PercentAndReportsTheActualInputBudget() throws Exception {
        RequestContextManager manager = new RequestContextManager(config);
        Map<String,Object> probe = request(Arrays.asList(message("system", ""), message("user", "保留这个问题")));
        manager.prepare(probe);
        RequestContextManager.Usage initial = manager.getUsage();
        int length = initial.inputBudget * 87 / 100 - initial.used;
        Map<String,Object> actual = request(Arrays.asList(message("assistant", repeat("资料", length / 6)),
                message("user", "保留这个问题")));
        Map<String,Object> prepared = manager.prepare(actual);
        RequestContextManager.Usage usage = manager.getUsage();
        assertTrue(usage.before * 100 >= usage.inputBudget * 85);
        assertTrue(usage.before * 100 < usage.inputBudget * 90);
        assertTrue(usage.used < usage.before);
        assertEquals(usage.window, usage.inputBudget + usage.output + usage.margin);
        assertEquals("保留这个问题", ((Map<?,?>)((List<?>)prepared.get("messages")).get(1)).get("content"));
    }

    @Test public void knowledgeReferencesCanShrinkWithoutDroppingUserGoal()throws Exception{
        String goal="用户目标：\n请假需要谁审批\n\n";
        String prompt=goal+"[本地知识库自动检索：参考]\n"+repeat("来源：审批制度，部门领导确认。",1500);
        RequestContextManager manager=new RequestContextManager(config);
        Map<String,Object> ready=manager.prepare(request(Collections.singletonList(message("user",prompt))));
        String compact=((Map<?,?>)((List<?>)ready.get("messages")).get(0)).get("content").toString();
        assertTrue(compact.startsWith(goal));assertTrue(compact.length()<prompt.length());
    }
    @Test public void shrinksOutputReservationForProtectedInput() throws Exception {
        RequestContextManager manager = new RequestContextManager(config);
        Map<String,Object> ready = manager.prepare(request(Collections.singletonList(message("user", repeat("x", 5000)))));
        assertTrue(((Number)ready.get("max_tokens")).intValue() < 4096);
        assertEquals(repeat("x",5000), ((Map<?,?>)((List<?>)ready.get("messages")).get(0)).get("content"));
    }
    @Test public void compactsDocumentWorkingMemoryButKeepsRequirementAndContinuation() throws Exception {
        String prompt = "用户需求：写三万字报告，禁止虚构数据\n参考上下文：" + repeat("参考资料\n",1000)
                + "\n全文提纲：\n" + repeat("# 第一章 分析\n",1000)
                + "\n继续写下一段约500字的正文，不要重复。";
        RequestContextManager manager = new RequestContextManager(config);
        Map<String,Object> ready = manager.prepare(request(Collections.singletonList(message("user",prompt))));
        String compact = ((Map<?,?>)((List<?>)ready.get("messages")).get(0)).get("content").toString();
        assertTrue(compact.startsWith("用户需求：写三万字报告，禁止虚构数据"));
        assertTrue(compact.endsWith("继续写下一段约500字的正文，不要重复。"));
        assertTrue(compact.length() < prompt.length());
    }
    private HttpServer server;
    private AppConfig config;
    private final ObjectMapper mapper=new ObjectMapper();
    @Before public void start() throws Exception {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/v1/models",exchange->{
            byte[] data="{\"data\":[{\"id\":\"test\",\"max_model_len\":8192}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200,data.length);exchange.getResponseBody().write(data);exchange.close();
        });
        server.start();
        config=new AppConfig("http://127.0.0.1:"+server.getAddress().getPort()+"/v1","","test",10,.2,8192,true,1,1);
    }
    @After public void stop(){server.stop(0);}
    private Map<String,Object> message(String role,String content){Map<String,Object> m=new LinkedHashMap<>();m.put("role",role);m.put("content",content);return m;}
    private Map<String,Object> request(List<Map<String,Object>> messages){Map<String,Object> r=new LinkedHashMap<>();r.put("model","test");r.put("max_tokens",8192);r.put("messages",messages);return r;}
    private String repeat(String value,int count){StringBuilder s=new StringBuilder();for(int i=0;i<count;i++)s.append(value);return s.toString();}
    @Test public void alignsToServiceWindowAndReservesOutput(){
        RequestContextManager manager=new RequestContextManager(config.withContextBudget(100000,131072,true));
        assertEquals(8192,manager.window());assertEquals(4096,manager.safeOutputTokens(8192));
    }
    @Test public void manualBudgetCanBeSmallerThanModel() throws Exception {
        RequestContextManager manager=new RequestContextManager(config.withContextBudget(4096,131072,true));
        Map<String,Object> ready=manager.prepare(request(Arrays.asList(message("system","保持规则"),message("user","当前问题"))));
        assertEquals(4096,manager.window());assertEquals(2048,ready.get("max_tokens"));
        assertTrue(manager.getStatus().contains("已对齐服务窗口"));
    }
    @Test public void compactsToolResultsWithoutBreakingTheirPairOrCurrentQuestion() throws Exception {
        Map<String,Object> assistant=message("assistant","");
        assistant.put("tool_calls",mapper.readValue("[{\"id\":\"call-1\",\"type\":\"function\",\"function\":{\"name\":\"readFiles\",\"arguments\":\"{}\"}}]",List.class));
        Map<String,Object> tool=message("tool","文件：Demo.java\n"+repeat("历史数据\n",3000)+"\nNEXT_LINE=120\n错误：字段不存在");tool.put("tool_call_id","call-1");
        List<Map<String,Object>> messages=Arrays.asList(message("system","不允许修改未经确认的文件"),message("user","原始目标"),assistant,tool,message("user","请继续分析字段错误"));
        RequestContextManager manager=new RequestContextManager(config);
        Map<String,Object> ready=manager.prepare(request(messages));
        List<?> compact=(List<?>)ready.get("messages");
        assertEquals(5,compact.size());
        assertEquals("call-1",((Map<?,?>)compact.get(3)).get("tool_call_id"));
        assertEquals("请继续分析字段错误",((Map<?,?>)compact.get(4)).get("content"));
        assertTrue(((Map<?,?>)compact.get(3)).get("content").toString().contains("NEXT_LINE"));
        assertTrue(tool.get("content").toString().length()>10000); // Original observation survives.
        assertTrue(manager.getStatus().contains("已压缩"));
    }
    @Test public void neverTruncatesAnOversizedCurrentQuestion() throws Exception {
        String question=repeat("必须逐条理解此问题",2000);
        try{new RequestContextManager(config).prepare(request(Arrays.asList(message("system","rules"),message("user",question))));fail();}
        catch(java.io.IOException expected){assertTrue(expected.getMessage().contains("不会删改当前问题"));}
    }
    @Test public void usesServerTokenizerInsteadOfTreatingCharactersAsTokens() throws Exception {
        server.createContext("/tokenize",exchange->{
            byte[] data="{\"count\":600}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200,data.length);exchange.getResponseBody().write(data);exchange.close();
        });
        String question=repeat("中文内容",3000);
        RequestContextManager manager=new RequestContextManager(config);
        Map<String,Object> ready=manager.prepare(request(Collections.singletonList(message("user",question))));
        assertEquals(question,((Map<?,?>)((List<?>)ready.get("messages")).get(0)).get("content"));
        assertTrue(manager.getStatus().contains("上下文输入 600"));assertFalse(manager.getStatus().contains("估算输入"));
    }
    @Test public void fallbackWindowIsExplicitWhenAutoDetectionIsDisabled() throws Exception {
        RequestContextManager manager=new RequestContextManager(config.withContextBudget(10000,6000,false));
        manager.prepare(request(Collections.singletonList(message("user","你好"))));
        assertEquals(6000,manager.window());assertTrue(manager.getStatus().contains("手动值"));
    }
    @Test public void acceptsOnlyExplicitServerContextWindowNotArbitraryNumbers(){
        RequestContextManager manager=new RequestContextManager(config.withContextBudget(100000,100000,false));
        assertFalse(manager.acceptServerWindowError("request used 60000 tokens"));
        assertTrue(manager.acceptServerWindowError("This model's maximum context length is 4096 tokens. You requested 7000."));
        assertEquals(4096,manager.window());
    }
}
