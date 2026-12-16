package com.company.aicoding.ai;
import org.junit.Test;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;
public class LocalReferenceContextTest {
 private static Map<String,Object> message(String role,Object content){Map<String,Object> map=new LinkedHashMap<String,Object>();map.put("role",role);map.put("content",content);return map;}
 @Test public void nativeDatabaseAndMultimodalRequestsGetReferencesWithoutAttachments()throws Exception{
  String old=System.getProperty("user.home");Path home=Files.createTempDirectory("references-");
  try{System.setProperty("user.home",home.toString());Path kb=home.resolve(".ai-coding-client/knowledge");Files.createDirectories(kb);Files.write(kb.resolve("enabled"),new byte[]{1});Files.write(kb.resolve("one.txt"),"来源：员工手册.docx\n员工请假流程：先提交申请，再由部门领导审批。".getBytes(StandardCharsets.UTF_8));
   Path memory=home.resolve(".ai-coding-client/memory");Files.createDirectories(memory);Files.write(memory.resolve("enabled"),new byte[]{1});Files.write(memory.resolve("personal.txt"),"回答请简明".getBytes(StandardCharsets.UTF_8));
   for(boolean visual:new boolean[]{false,true}){List<Map<String,Object>> messages=new ArrayList<Map<String,Object>>();messages.add(message("system","遵守输出协议"));Object content="历史对话摘要：\n不相关材料\n\n用户目标：\n员工请假流程是什么\n\n请根据目标选择工具。";
    if(visual){List<Map<String,Object>> parts=new ArrayList<Map<String,Object>>();parts.add(message("unused","unused"));parts.clear();Map<String,Object> text=new LinkedHashMap<String,Object>();text.put("type","text");text.put("text",content);parts.add(text);Map<String,Object> image=new LinkedHashMap<String,Object>();image.put("type","image_url");image.put("image_url",Collections.singletonMap("url","data:image/png;base64,test"));parts.add(image);content=parts;}
    messages.add(message("user",content));messages.add(message("assistant",null));messages.add(message("tool","工具结果不应成为检索词"));messages.add(message("user","工具失败：请换一个查询，不应替换原始目标"));Map<String,Object> request=new LinkedHashMap<String,Object>();request.put("messages",messages);
    assertTrue(LocalReferenceContext.apply(request).contains("命中"));String decorated=messages.get(1).toString();assertTrue(decorated.contains("部门领导审批"));assertTrue(messages.get(0).toString().contains("回答请简明"));
    LocalReferenceContext.apply(request);assertEquals(decorated,messages.get(1).toString());if(visual)assertTrue(decorated.contains("data:image/png;base64,test"));
   }
   Files.delete(kb.resolve("enabled"));
   assertTrue(com.company.aicoding.ui.LocalKnowledge.retrieve("员工请假").contains("部门领导审批"));
   Files.createFile(kb.resolve("off"));
   assertEquals("",com.company.aicoding.ui.LocalKnowledge.retrieve("员工请假"));
  }finally{System.setProperty("user.home",old);}
 }
 @Test public void queryDoesNotSearchHistoryOrToolInstructions(){for(String marker:new String[]{"用户目标：","用户当前目标：","用户问题："})assertEquals("员工请假",LocalReferenceContext.query("历史对话摘要：\n报销很多\n\n"+marker+"\n员工请假\n\n请根据目标工具"));}
}
