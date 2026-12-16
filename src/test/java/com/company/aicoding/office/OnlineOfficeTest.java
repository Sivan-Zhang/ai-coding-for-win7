package com.company.aicoding.office;
import org.junit.*;
import static org.junit.Assert.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.util.*;
public class OnlineOfficeTest {
 @Test public void savesAndPreservesConcurrentLocalChange()throws Exception{
  String old=System.getProperty("user.home");Path home=Files.createTempDirectory("online-office-test");System.setProperty("user.home",home.toString());
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);final int[] version={0};final byte[][] data={"PK-original".getBytes(StandardCharsets.UTF_8)};String base="http://127.0.0.1:"+server.getAddress().getPort();
  server.createContext("/health", exchange -> { exchange.sendResponseHeaders(200,-1); exchange.close(); });
  String engine="/web-apps/apps/api/documents/api.js";
  server.createContext(engine, exchange -> { exchange.sendResponseHeaders(200,-1); exchange.close(); });
  server.createContext("/editor/test", exchange -> {
   byte[] page=("<script src='"+base+engine+"'></script>").getBytes(StandardCharsets.UTF_8);
   exchange.sendResponseHeaders(200,page.length);
   try(java.io.OutputStream output=exchange.getResponseBody()){output.write(page);}
  });
  server.createContext("/api/sessions",exchange->{byte[] result;if(!"Bearer test".equals(exchange.getRequestHeaders().getFirst("Authorization"))){exchange.sendResponseHeaders(401,-1);exchange.close();return;}
   String path=exchange.getRequestURI().getPath();if(path.equals("/api/sessions")){while(exchange.getRequestBody().read()!=-1){}result=("{\"id\":\"11111111-1111-1111-1111-111111111111\",\"editorUrl\":\""+base+"/editor/test\"}").getBytes("UTF-8");}
   else if(path.endsWith("download"))result=data[0];else result=("{\"version\":"+version[0]+"}").getBytes("UTF-8");exchange.sendResponseHeaders(200,result.length);exchange.getResponseBody().write(result);exchange.close();});server.start();
  try{OnlineOffice.configure(base,"test",true);Path file=home.resolve("test.docx");Files.write(file,data[0]);OnlineOffice.Session session=OnlineOffice.open(file.toFile());data[0]="PK-first-save".getBytes("UTF-8");version[0]=1;assertTrue(session.synchronize().contains("已保存到本地"));assertArrayEquals(data[0],Files.readAllBytes(file));Files.write(file,"PK-local-change".getBytes("UTF-8"));data[0]="PK-second-save".getBytes("UTF-8");version[0]=2;assertTrue(session.synchronize().contains("另存"));assertEquals("PK-local-change",new String(Files.readAllBytes(file),"UTF-8"));assertNull(session.synchronize());}
  finally{server.stop(0);System.setProperty("user.home",old);}
 }
}
