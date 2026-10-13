package com.company.aicoding.ai;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class LongDocumentGeneratorTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    @Test public void recognizesLongProseButNotCodeOrQuestions() {
        assertEquals(30000, LongDocumentGenerator.requestedLength("帮我写一个3万字的文档"));
        assertEquals(30000, LongDocumentGenerator.requestedLength("撰写三万字报告"));
        assertEquals(8000, LongDocumentGenerator.requestedLength("生成8000字方案"));
        assertEquals(0, LongDocumentGenerator.requestedLength("3万字的文档有多长"));
        assertEquals(0, LongDocumentGenerator.requestedLength("写30000字代码"));
    }
    @Test public void resumesCommittedChunksWithoutOverwritingTarget() throws Exception {
        File target = new File(temp.getRoot(), "report.md");
        AtomicInteger calls = new AtomicInteger();
        LongDocumentGenerator generator = new LongDocumentGenerator();
        String first = repeat('甲', 1000);
        try {
            generator.generate(target, "写报告", "", 2000, prompt -> {
                int i = calls.incrementAndGet();
                if(i == 1) return "# 第一章\n# 第二章";
                if(i == 2) return first;
                throw new IOException("模拟断线");
            }, null);
            fail();
        } catch(IOException ex) { assertTrue(ex.getMessage().contains("已保存草稿")); }
        assertFalse(target.exists());
        calls.set(0);
        String result = generator.generate(target, "写报告", "", 2000, prompt -> {
            calls.incrementAndGet();
            assertTrue(prompt.contains("已写正文 1000 字"));
            return repeat('乙', 1000);
        }, null);
        assertEquals(1, calls.get());
        assertEquals(first + "\n\n" + repeat('乙', 1000), result);
        assertFalse(target.exists());
    }
    @Test public void retriesTruncatedChunkAndNeverCommitsIt() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        File target = new File(temp.getRoot(), "retry.md");
        String result = new LongDocumentGenerator().generate(target, "测试", "", 400, prompt -> {
            int n = calls.incrementAndGet();
            if(n == 1) return "提纲";
            if(n == 2) throw new ModelOutputTruncatedException("length");
            assertTrue(prompt.contains("约200字"));
            return repeat('文', 400);
        }, null);
        assertEquals(400, result.length());
        assertEquals(3, calls.get());
    }
    @Test public void cancellationDoesNotCallModel() throws Exception {
        Thread.currentThread().interrupt();
        try {
            new LongDocumentGenerator().generate(new File(temp.getRoot(), "cancel.md"), "任务", "", 30000,
                    prompt -> { fail("模型不应被调用"); return ""; }, null);
            fail();
        } catch(IOException ex) { assertTrue(ex.getMessage().contains("中断")); }
        finally { Thread.interrupted(); }
    }
    @Test public void incrementalPreviewAndResumeMetadataSurviveAnInterruptedDocument() throws Exception {
        File target=new File(temp.getRoot(),"report.md");AtomicInteger calls=new AtomicInteger(),previews=new AtomicInteger();
        String requirement="写一个6000字报告";
        try{
            new LongDocumentGenerator().generate(target,requirement,"",6000,prompt->{
                int n=calls.incrementAndGet();if(n==1)return "提纲";if(n==2)return repeat('文',1500);throw new IOException("断线");
            },new LongDocumentGenerator.Progress(){public void update(String message){}public void onChunk(String content,int count,int goal){previews.incrementAndGet();assertEquals(1500,count);}});
            fail();
        }catch(IOException expected){assertTrue(expected.getMessage().contains("已保存草稿"));}
        assertEquals(1,previews.get());assertFalse(target.exists());
        LongDocumentGenerator.ResumeTask task=LongDocumentGenerator.findResumeTask(temp.getRoot(),"继续完成",java.util.Collections.<String>emptyList());
        assertNotNull(task);assertEquals(requirement,task.requirement);assertEquals(6000,task.goal);
        assertNull(LongDocumentGenerator.findResumeTask(temp.getRoot(),"继续分析代码错误",java.util.Collections.<String>emptyList()));
    }
    @Test public void createsAppendEditsWithoutModelRepeatingExistingDocument() throws Exception {
        File target=new File(temp.getRoot(),"existing.md");String existing="# 已完成章节\n正文内容";
        Files.write(target.toPath(),existing.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        com.company.aicoding.model.SelectedFile file=new com.company.aicoding.model.SelectedFile(target,"existing.md",existing);
        com.company.aicoding.model.AiChangeResponse response=OpenAiCompatibleClient.documentResponse(file,existing+"\n\n新章节", "增量预览");
        assertNull(response.getChanges().get(0).getNewContent());assertEquals(1,response.getChanges().get(0).getEdits().size());
        new com.company.aicoding.apply.ChangeValidator(temp.getRoot()).bindAndValidate(response.getChanges(),java.util.Collections.singletonList(file));
        assertEquals(existing+"\n\n新章节",response.getChanges().get(0).getNewContent());
        assertEquals(existing,new String(Files.readAllBytes(target.toPath()),java.nio.charset.StandardCharsets.UTF_8));
    }
    @Test public void retainsTruncatedProseAndContinuesWithoutRegeneratingIt() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        String partial = repeat('甲', 500);
        String result = new LongDocumentGenerator().generate(new File(temp.getRoot(), "partial.md"), "写报告", "", 1000,
                prompt -> {
                    int n = calls.incrementAndGet();
                    if (n == 1) return "提纲";
                    if (n == 2) throw new ModelOutputTruncatedException("length", partial);
                    assertTrue(prompt.contains("已写正文 500 字"));
                    return repeat('乙', 500);
                }, null);
        assertEquals(3, calls.get());
        assertEquals(partial + "\n\n" + repeat('乙', 500), result);
    }
    private static String repeat(char c, int length) {
        char[] chars = new char[length]; java.util.Arrays.fill(chars, c); return new String(chars);
    }
    @Test public void actualClientBuildsThirtyThousandCharacterPreviewInChunks() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        AtomicInteger progress = new AtomicInteger();
        com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(
                new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            while (exchange.getRequestBody().read() != -1) { }
            int index = requests.incrementAndGet();
            String chunk = index == 1 ? "第一章背景，第二章设计，第三章结论" : repeat((char)('甲' + index), 1000);
            byte[] body = ("{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"" + chunk + "\"}}]}")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body); exchange.close();
        });
        server.start();
        try {
            com.company.aicoding.config.AppConfig config = new com.company.aicoding.config.AppConfig(
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "", "test", 10, .2, 8192, true, 200000, 800000);
            File target = new File(temp.getRoot(), "document.md");
            com.company.aicoding.model.SelectedFile file = new com.company.aicoding.model.SelectedFile(
                    target, "document.md", "", "UTF-8", false, true);
            com.company.aicoding.model.AiChangeResponse result = new OpenAiCompatibleClient(config).generateChangesStream(
                    "写一个3万字的文档", java.util.Collections.singletonList(file), "", new OpenAiCompatibleClient.StreamListener() {
                        public void onDelta(String delta) { }
                        public void onProgress(String message) { progress.incrementAndGet(); }
                    });
            new com.company.aicoding.apply.ChangeValidator(temp.getRoot()).bindAndValidate(
                    result.getChanges(), java.util.Collections.singletonList(file));
            assertEquals(30000, result.getChanges().get(0).getNewContent().replaceAll("\\s", "").length());
            assertEquals(31, requests.get());
            assertTrue(progress.get() >= 30);
            assertFalse(target.exists());
        } finally { server.stop(0); }
    }
}
