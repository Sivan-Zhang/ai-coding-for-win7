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
 @Test public void realSerializedChatAndBothNativeProtocolsIncludeLocalSources()throws Exception{
  String old=System.getProperty("user.home");Path home=Files.createTempDirectory("knowledge-http-");List<String> requests=new ArrayList<String>();HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  try{
   System.setProperty("user.home",home.toString());Path kb=home.resolve(".ai-coding-client/knowledge");Files.createDirectories(kb);Files.write(kb.resolve("enabled"),new byte[]{1});Files.write(kb.resolve("policy.txt"),"来源：审批制度.docx\n请假审批须交部门领导确认。".getBytes(StandardCharsets.UTF_8));
   server.createContext("/v1/chat/completions",exchange->{ByteArrayOutputStream output=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;while((n=exchange.getRequestBody().read(buffer))!=-1)output.write(buffer,0,n);requests.add(new String(output.toByteArray(),StandardCharsets.UTF_8));byte[] response="{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"role\":\"assistant\",\"content\":\"已根据制度回答\"}}]}".getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,response.length);exchange.getResponseBody().write(response);exchange.close();});server.start();
   AppConfig config=new AppConfig("http://127.0.0.1:"+server.getAddress().getPort()+"/v1","","test",10,.2,4096,true,200000,800000);
   OpenAiCompatibleClient client=new OpenAiCompatibleClient(config);String goal="请假审批怎么办";
   client.chat(goal,Collections.emptyList(),"");client.decideAgentAction(client.startAgentSession(goal,""),goal,"","");client.decideDatabaseAgentAction(client.startDatabaseAgentSession(goal,""),goal,"","");
   assertEquals(3,requests.size());for(String request:requests){assertTrue(request,request.contains("部门领导确认"));assertTrue(request,request.contains("审批制度.docx"));assertEquals(1,request.split("\\[本地知识库自动检索：",-1).length-1);}
  }finally{server.stop(0);System.setProperty("user.home",old);}
 }
}
