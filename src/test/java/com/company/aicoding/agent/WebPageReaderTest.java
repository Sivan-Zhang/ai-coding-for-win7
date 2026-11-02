package com.company.aicoding.agent;
import org.junit.*;import org.junit.rules.TemporaryFolder;import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import static org.junit.Assert.*;
public class WebPageReaderTest {
 @Rule public TemporaryFolder temp=new TemporaryFolder();
 @Test public void extractsTextLinksAndDoesNotFollowRedirects()throws Exception{
  com.sun.net.httpserver.HttpServer server=com.sun.net.httpserver.HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/page",e->{byte[] bytes="<html><title>测试页面</title><script>stealSecrets()</script><body><h1>使用说明</h1><a href='/next'>下一页</a></body></html>".getBytes(StandardCharsets.UTF_8);e.getResponseHeaders().set("Content-Type","text/html; charset=UTF-8");e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);e.close();});
  server.createContext("/redirect",e->{e.getResponseHeaders().set("Location","/page");e.sendResponseHeaders(302,-1);e.close();});server.start();
  try{String base="http://127.0.0.1:"+server.getAddress().getPort();File root=temp.newFolder();String result=new WebPageReader().read(root,base+"/page");assertTrue(result.contains("使用说明"));assertTrue(result.contains(base+"/next"));assertFalse(result.contains("stealSecrets"));assertTrue(new File(root,".codewise-web-cache").list().length>0);
   result=new WebPageReader().read(root,base+"/redirect");assertTrue(result.contains("尚未访问"));assertFalse(result.contains("使用说明"));
  }finally{server.stop(0);}
 }
 @Test public void rejectsCredentialsFilesAndMetadata()throws Exception{for(String url:new String[]{"file:///secret","http://user:pw@host/","http://169.254.169.254/latest/"})try{WebPageReader.validate(url);fail(url);}catch(IOException expected){}}
}
