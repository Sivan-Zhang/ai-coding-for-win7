package com.company.aicoding.agent;
import org.junit.*;import org.junit.rules.TemporaryFolder;import java.io.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.lang.reflect.*;import static org.junit.Assert.*;
public class TerminalLogReaderTest {
 @Rule public TemporaryFolder temp=new TemporaryFolder();
 @Test public void readsPowerShellUtf16AndKeepsReceivingAfterDisplayLimit()throws Exception{
  Path log=temp.newFile("terminal.log").toPath();try(OutputStream out=Files.newOutputStream(log)){out.write(255);out.write(254);out.write("中文第一行\r\n".getBytes(StandardCharsets.UTF_16LE));}
  Class<?> session=Class.forName("com.company.aicoding.agent.VisibleTerminalBridge$Session");Constructor<?> constructor=session.getDeclaredConstructor(String.class,File.class,String.class,Process.class,int.class,Path.class,Path.class,VisibleTerminalBridge.OutputListener.class);constructor.setAccessible(true);
  Object state=constructor.newInstance("test",temp.getRoot(),"echo",null,30,log,temp.newFile("status.txt").toPath(),null);
  Method refresh=VisibleTerminalBridge.class.getDeclaredMethod("refreshOutput",session);refresh.setAccessible(true);Field output=session.getDeclaredField("output");output.setAccessible(true);
  VisibleTerminalBridge bridge=new VisibleTerminalBridge();refresh.invoke(bridge,state);assertTrue(output.get(state).toString().contains("中文第一行"));assertFalse(output.get(state).toString().contains("\0"));
  char[] huge=new char[40000];java.util.Arrays.fill(huge,'字');Files.write(log,new String(huge).getBytes(StandardCharsets.UTF_16LE),StandardOpenOption.APPEND);refresh.invoke(bridge,state);
  Files.write(log,"最新输出".getBytes(StandardCharsets.UTF_16LE),StandardOpenOption.APPEND);refresh.invoke(bridge,state);
  assertTrue(output.get(state).toString().endsWith("最新输出"));assertTrue(output.get(state).toString().length()<=24000);
 }
}
