package com.company.aicoding.ui;
import org.junit.Test;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;
public class KnowledgeIndexTest {
 @Test public void retrievalHasSourcesRefreshesAndDoesNotInventMisses()throws Exception{
  Path kb=Files.createTempDirectory("knowledge-");Files.write(kb.resolve("enabled"),new byte[]{1});Files.write(kb.resolve("retrieval.properties"),"embedding.url=http://127.0.0.1:0/embeddings".getBytes(StandardCharsets.US_ASCII));
  Files.write(kb.resolve("a.txt"),"来源：财务制度.docx\n差旅报销必须附发票和审批单。".getBytes(StandardCharsets.UTF_8));
  KnowledgeIndex.Result result=KnowledgeIndex.search(kb,"差旅报销需要什么");assertTrue(result.context.contains("财务制度.docx"));assertTrue(result.context.contains("发票"));
  assertEquals("",KnowledgeIndex.search(kb,"鹈鹕骑车动画").context);assertTrue(KnowledgeIndex.search(kb,"鹈鹕骑车动画").status.contains("未命中"));
  Files.delete(kb.resolve("a.txt"));assertEquals("",KnowledgeIndex.search(kb,"差旅报销").context);
 }
}
