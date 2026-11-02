package com.company.aicoding.ui;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.agent.AgentAction;
import com.company.aicoding.session.*;
import com.company.aicoding.office.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import javax.swing.*;
import java.io.*;
import java.awt.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Real MainFrame worker, real Office files, background shell and bounded modal confirmation. */
public final class OfficeUpgradeSmoke {
 static Object get(Object o,String n)throws Exception{Field f=MainFrame.class.getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void set(Object o,String n,Object v)throws Exception{Field f=MainFrame.class.getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
 static Object call(Object o,String n,Class<?>[] types,Object...args)throws Exception{Method m=MainFrame.class.getDeclaredMethod(n,types);m.setAccessible(true);return m.invoke(o,args);}
 static void screenshot(Component c,File f)throws Exception{java.awt.image.BufferedImage img=new java.awt.image.BufferedImage(c.getWidth(),c.getHeight(),1);Graphics2D g=img.createGraphics();c.printAll(g);g.dispose();javax.imageio.ImageIO.write(img,"png",f);}
 public static void main(String[] args)throws Exception{
  File home=new File(System.getProperty("user.home"));if(!home.getPath().contains("tmp"))throw new AssertionError("isolated home required");home.mkdirs();File root=new File(home,"project");root.mkdirs();ObjectMapper json=new ObjectMapper();AtomicInteger count=new AtomicInteger();
  com.sun.net.httpserver.HttpServer server=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/v1/chat/completions",e->{try{json.readTree(e.getRequestBody());int i=count.getAndIncrement();ObjectNode response=json.createObjectNode(),choice=response.putArray("choices").addObject(),message=choice.putObject("message");if(i<3){String[] files={"报告.docx","统计.xlsx","汇报.pptx"};String[] operations={"{\"op\":\"paragraph\",\"heading\":1,\"text\":\"测试报告\"}","{\"op\":\"cells\",\"rows\":[[\"项目\",\"数值\"],[\"完成\",10]]}","{\"op\":\"slide\",\"layout\":\"cover\",\"title\":\"AI Coding for Win7\",\"text\":\"办公工作台 · 自动化回归\"}"};ObjectNode arguments=json.createObjectNode();arguments.putArray("paths").add(files[i]);arguments.put("query","{\"create\":true,\"theme\":\"blue\",\"operations\":["+operations[i]+"]}");ObjectNode tool=message.putArray("tool_calls").addObject();tool.put("id","office-"+i).put("type","function");tool.putObject("function").put("name","officeWrite").put("arguments",json.writeValueAsString(arguments));choice.put("finish_reason","tool_calls");}else{message.put("content","三个办公文件均已保存。");choice.put("finish_reason","stop");}byte[] body=json.writeValueAsBytes(response);e.getResponseHeaders().set("Content-Type","application/json");e.sendResponseHeaders(200,body.length);e.getResponseBody().write(body);}finally{e.close();}});server.start();MainFrame[] frame={null};
  try{
   SwingUtilities.invokeAndWait(()->{try{WorkspaceTheme.install();frame[0]=new MainFrame(new AppConfig("http://127.0.0.1:"+server.getAddress().getPort()+"/v1","","qwen",30,.2,4096,true,0,0).withAutoApproveAgentActions(true));set(frame[0],"projectRoot",root);ProjectStore store=(ProjectStore)get(frame[0],"projectStore");ProjectRecord record=store.addOrUpdateProject(root);set(frame[0],"currentProject",record);set(frame[0],"currentConversation",store.createConversation(record.getId(),"办公联调"));((CardLayout)get(frame[0],"cardLayout")).show((JPanel)get(frame[0],"cardPanel"),"workspace");frame[0].setSize(1500,960);frame[0].setVisible(true);call(frame[0],"generateAuto",new Class<?>[]{String.class,java.util.List.class},"帮我生成Word、Excel和PPT文件",new ArrayList<>());}catch(Exception ex){throw new RuntimeException(ex);}});
   boolean finished=false;for(int i=0;i<450&&!finished;i++){Thread.sleep(100);final boolean[] done={false};SwingUtilities.invokeAndWait(()->{try{@SuppressWarnings("unchecked") java.util.List<ConversationMessage> messages=(java.util.List<ConversationMessage>)get(frame[0],"conversationMessages");if(!messages.isEmpty()){ConversationMessage last=messages.get(messages.size()-1);if("failed".equals(last.getTaskStatus()))throw new AssertionError(last.getContent());done[0]="completed".equals(last.getTaskStatus());}}catch(Exception ex){throw new RuntimeException(ex);}});finished=done[0];}
   if(!finished||count.get()!=4)throw new AssertionError("Office workflow did not finish: requests="+count.get());for(String name:new String[]{"报告.docx","统计.xlsx","汇报.pptx"})if(!new File(root,name).isFile())throw new AssertionError("Missing "+name);
   AgentAction command=new AgentAction();command.setCommand("echo CODEWISE_BACKGROUND_OK");command.setTimeoutSeconds(5);String result=(String)call(frame[0],"executeConfirmedCommand",new Class<?>[]{AgentAction.class},command);if(!result.contains("state=completed")||!result.contains("CODEWISE_BACKGROUND_OK"))throw new AssertionError(result);
   command.setCommand("cmd /q");result=(String)call(frame[0],"startConfirmedCommand",new Class<?>[]{AgentAction.class},command);String id=result.split("命令会话：")[1].split("\n")[0].trim();AgentAction input=new AgentAction();input.setSessionId(id);input.setInput("echo INPUT_OK");input.setAppendNewline(true);call(frame[0],"writeCommandInput",new Class<?>[]{AgentAction.class},input);call(frame[0],"stopCommand",new Class<?>[]{AgentAction.class},input);
   for(String file:new String[]{"报告.docx","统计.xlsx","汇报.pptx"}){SwingUtilities.invokeAndWait(()->{try{call(frame[0],"openOfficePreview",new Class<?>[]{File.class,boolean.class},new File(root,file),true);}catch(Exception ex){throw new RuntimeException(ex);}});Thread.sleep(1200);SwingUtilities.invokeAndWait(()->{try{OfficePreviewPanel panel=(OfficePreviewPanel)get(frame[0],"officePreview");Field s=OfficePreviewPanel.class.getDeclaredField("status");s.setAccessible(true);String text=((JLabel)s.get(panel)).getText();if(text.contains("失败")||text.contains("正在"))throw new AssertionError(text);((TerminalDock)get(frame[0],"terminalDock")).setVisible(true);frame[0].validate();screenshot(frame[0],new File(home,file+".png"));}catch(Exception ex){throw new RuntimeException(ex);}});}
   final boolean[] bounded={false};SwingUtilities.invokeAndWait(()->{javax.swing.Timer timer=new javax.swing.Timer(300,null);timer.addActionListener(e->{try{for(Window w:Window.getWindows())if(w instanceof JDialog&&w.isVisible()&&((JDialog)w).getTitle().equals("长命令确认")){Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();if(!screen.contains(w.getBounds()))throw new AssertionError("Dialog outside screen");screenshot(w,new File(home,"confirmation.png"));bounded[0]=true;w.dispose();timer.stop();}}catch(Exception ex){throw new RuntimeException(ex);}});timer.start();OperationConfirmDialog.show(frame[0],"长命令确认","powershell -EncodedCommand "+String.join("",Collections.nCopies(10000,"QUJD")));});if(!bounded[0])throw new AssertionError("Dialog not tested");
   SwingUtilities.invokeAndWait(()->{ExtensionsDialog dialog=new ExtensionsDialog(frame[0],new LinkedHashSet<>(),()->{});dialog.setVisible(false);dialog.dispose();});
   System.out.println("PASS: real model/tool workflow saves all 3 Office formats; previews render; shell runs without confirmation under auto-approval; managed stdin works; long dialog stays on screen.");
  }finally{server.stop(0);if(frame[0]!=null)SwingUtilities.invokeAndWait(()->{try{((com.company.aicoding.agent.LocalCommandExecutor)get(frame[0],"commandExecutor")).stopAllSessions();}catch(Exception ignored){}frame[0].dispose();});}
  System.exit(0);
 }
}
