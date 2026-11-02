package com.company.aicoding.ui;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.project.*;
import com.company.aicoding.agent.AgentAction;
import com.company.aicoding.session.*;
import javax.swing.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Mock model, real MainFrame worker + real project-scoped file operation. Isolated test home only. */
public final class AgentUpgradeSmoke {
 static Object get(Object o,String n)throws Exception{Field f=MainFrame.class.getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void set(Object o,String n,Object v)throws Exception{Field f=MainFrame.class.getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 static Object call(Object o,String n,Class<?>[] types,Object...args)throws Exception{Method m=MainFrame.class.getDeclaredMethod(n,types);m.setAccessible(true);return m.invoke(o,args);}
 public static void main(String[] args)throws Exception{
  File home=new File(System.getProperty("user.home"));if(!home.getPath().contains("tmp"))throw new AssertionError("isolated home required");home.mkdirs();
  File root=new File(home,"project");root.mkdirs();Files.write(new File(root,"obsolete.txt").toPath(),"recover me".getBytes("UTF-8"));
  List<FileNode> references=new ArrayList<>();
  for(int i=0;i<200;i++){File image=new File(root,"picture-"+i+".png");javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2,2,java.awt.image.BufferedImage.TYPE_INT_RGB),"png",image);references.add(new FileNode(image,image.getName(),false));}
  AtomicInteger requests=new AtomicInteger(),maximum=new AtomicInteger();List<String> payloads=new java.util.concurrent.CopyOnWriteArrayList<>();
  com.sun.net.httpserver.HttpServer server=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/v1/chat/completions",e->{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] data=new byte[4096];int n;while((n=e.getRequestBody().read(data))!=-1)b.write(data,0,n);String body=new String(b.toByteArray(),"UTF-8");payloads.add(body);maximum.set(Math.max(maximum.get(),b.size()));
   String response=requests.getAndIncrement()==0?"{\"choices\":[{\"message\":{\"tool_calls\":[{\"id\":\"delete-1\",\"type\":\"function\",\"function\":{\"name\":\"deleteFile\",\"arguments\":\"{\\\"paths\\\":[\\\"obsolete.txt\\\"]}\"}}]},\"finish_reason\":\"tool_calls\"}]}":"{\"choices\":[{\"message\":{\"content\":\"已移入项目恢复区，未永久删除。\"},\"finish_reason\":\"stop\"}]}";
   byte[] result=response.getBytes("UTF-8");e.getResponseHeaders().set("Content-Type","application/json");e.sendResponseHeaders(200,result.length);e.getResponseBody().write(result);e.close();});server.start();
  MainFrame[] frame={null};
  try{
   SwingUtilities.invokeAndWait(()->{try{WorkspaceTheme.install();frame[0]=new MainFrame(new AppConfig("http://127.0.0.1:"+server.getAddress().getPort()+"/v1","","qwen",30,.2,4096,true,0,0).withAutoApproveAgentActions(true));set(frame[0],"projectRoot",root);
    ProjectStore store=(ProjectStore)get(frame[0],"projectStore");ProjectRecord project=store.addOrUpdateProject(root);set(frame[0],"currentProject",project);set(frame[0],"currentConversation",store.createConversation(project.getId(),"工具升级回归"));
    call(frame[0],"generateAuto",new Class<?>[]{String.class,List.class},"帮我删除 obsolete.txt 文件",references);
   }catch(Exception ex){throw new RuntimeException(ex);}});
   boolean finished=false;
   for(int i=0;i<300&&!finished;i++){Thread.sleep(100);final boolean[] done={false};SwingUtilities.invokeAndWait(()->{try{@SuppressWarnings("unchecked") List<ConversationMessage> messages=(List<ConversationMessage>)get(frame[0],"conversationMessages");if(!messages.isEmpty()){ConversationMessage message=messages.get(messages.size()-1);if("failed".equals(message.getTaskStatus()))throw new AssertionError(message.getContent());done[0]="completed".equals(message.getTaskStatus());}}catch(Exception ex){throw new RuntimeException(ex);}});finished=done[0];}
   if(!finished||new File(root,"obsolete.txt").exists())throw new AssertionError("Agent delete did not complete");
   for(String body:payloads)if(body.contains("data:image"))throw new AssertionError("Bulk selected images were eagerly uploaded");if(maximum.get()>80000)throw new AssertionError("Oversized request: "+maximum.get());
   File[] records=new File(root,".codewise-operations").listFiles(File::isDirectory);if(records==null||records.length!=1)throw new AssertionError("Recovery record absent");
   AgentAction restore=new AgentAction();restore.setAction("restoreFile");restore.setQuery(records[0].getName());call(frame[0],"executeAgentTool",new Class<?>[]{AgentAction.class},restore);
   if(!"recover me".equals(new String(Files.readAllBytes(new File(root,"obsolete.txt").toPath()),"UTF-8")))throw new AssertionError("Restore changed content");
   System.out.println("PASS: real worker deletes and restores through authorized tools; 200 checked images not uploaded; max request bytes="+maximum.get()+"; requests="+requests.get());
  }finally{server.stop(0);if(frame[0]!=null)SwingUtilities.invokeAndWait(()->frame[0].dispose());}
  System.exit(0);
 }
}
