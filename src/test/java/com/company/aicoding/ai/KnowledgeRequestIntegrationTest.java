package com.company.aicoding.ai;

import com.company.aicoding.config.AppConfig;
import com.sun.net.httpserver.HttpServer;
import org.junit.Test;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

public class KnowledgeRequestIntegrationTest {
 @Test public void knowledgeOnlyRequestExcludesMemoryToolsAndOfficeGuidance()throws Exception{
  String old=System.getProperty("user.home");Path home=Files.createTempDirectory("knowledge-only-http-");List<String> requests=new ArrayList<String>();HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  try{System.setProperty("user.home",home.toString());Path memory=home.resolve(".ai-coding-client/memory");Files.createDirectories(memory);Files.write(memory.resolve("enabled"),new byte[]{1});Files.write(memory.resolve("personal.txt"),"SECRET_MEMORY_NEVER_SEND".getBytes(StandardCharsets.UTF_8));
   server.createContext("/v1/chat/completions",exchange->{ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;while((n=exchange.getRequestBody().read(buffer))!=-1)bytes.write(buffer,0,n);requests.add(new String(bytes.toByteArray(),StandardCharsets.UTF_8));byte[] response="{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"role\":\"assistant\",\"content\":\"需要审批[1]\"}}]}".getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,response.length);exchange.getResponseBody().write(response);exchange.close();});server.start();
   OpenAiCompatibleClient client=new OpenAiCompatibleClient(new AppConfig("http://127.0.0.1:"+server.getAddress().getPort()+"/v1","","test",10,.2,4096,true,200000,800000));client.setWorkspaceMode("office");
   assertTrue(client.knowledgeChatStream("请假怎么办","[引用1] 制度 · Word 正文第2段：请假需要审批",delta->{}).contains("[1]"));
   assertFalse(requests.isEmpty());for(String request:requests){assertTrue(request.contains("Word 正文第2段"));assertFalse(request.contains("SECRET_MEMORY_NEVER_SEND"));assertFalse(request.contains("当前为办公模式"));assertFalse(request.contains("officeWrite"));assertFalse(request.contains("codewise_knowledge_only"));assertFalse(request.contains("\"tools\""));}
  }finally{server.stop(0);System.setProperty("user.home",old);}
 }
 @Test public void realSerializedChatAndBothNativeProtocolsIncludeLocalSources()throws Exception{
  String old=System.getProperty("user.home");Path home=Files.createTempDirectory("knowledge-http-");List<String> requests=new ArrayList<String>();HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  try{
   System.setProperty("user.home",home.toString());Path kb=home.resolve(".ai-coding-client/knowledge");Files.createDirectories(kb);Files.write(kb.resolve("enabled"),new byte[]{1});Files.write(kb.resolve("retrieval.properties"),"embedding.url=http://127.0.0.1:0/embeddings".getBytes(StandardCharsets.US_ASCII));Files.write(kb.resolve("policy.txt"),"来源：审批制度.docx\n请假审批须交部门领导确认。".getBytes(StandardCharsets.UTF_8));
   server.createContext("/v1/chat/completions",exchange->{ByteArrayOutputStream output=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;while((n=exchange.getRequestBody().read(buffer))!=-1)output.write(buffer,0,n);requests.add(new String(output.toByteArray(),StandardCharsets.UTF_8));byte[] response="{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"role\":\"assistant\",\"content\":\"已根据制度回答\"}}]}".getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,response.length);exchange.getResponseBody().write(response);exchange.close();});server.start();
   AppConfig config=new AppConfig("http://127.0.0.1:"+server.getAddress().getPort()+"/v1","","test",10,.2,4096,true,200000,800000);
   OpenAiCompatibleClient client=new OpenAiCompatibleClient(config);String goal="请假审批怎么办";
   client.chat(goal,Collections.emptyList(),"");client.decideAgentAction(client.startAgentSession(goal,""),goal,"","");client.decideDatabaseAgentAction(client.startDatabaseAgentSession(goal,""),goal,"","");
   client.setWorkspaceMode("office");client.decideAgentAction(client.startAgentSession(goal,""),goal,"","");assertTrue(requests.get(3).contains("当前为办公模式"));assertTrue(requests.get(3).contains("officeWrite"));
   assertEquals(4,requests.size());for(String request:requests){assertTrue(request,request.contains("部门领导确认"));assertTrue(request,request.contains("审批制度.docx"));assertEquals(1,request.split("\\[本地知识库自动检索：",-1).length-1);}
  }finally{server.stop(0);System.setProperty("user.home",old);}
 }
}
