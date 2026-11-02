package com.company.aicoding.agent;
import org.junit.*;import org.junit.rules.TemporaryFolder;import java.util.concurrent.atomic.AtomicInteger;import static org.junit.Assert.*;
public class InteractiveCommandTest {
 @Rule public TemporaryFolder temp=new TemporaryFolder();
 @Test public void stdinAndOutputContinueAfterLargeLogs()throws Exception{
  Assume.assumeTrue(System.getProperty("os.name").toLowerCase().contains("windows"));
  LocalCommandExecutor executor=new LocalCommandExecutor(true);AtomicInteger total=new AtomicInteger();
  try{
   LocalCommandExecutor.SessionResult start=executor.startSession(temp.newFolder(),"cmd /q",30,100,delta->total.addAndGet(delta.length()));String id=start.getSessionId();assertTrue(start.isRunning());
   executor.writeSessionInput(id,"for /L %i in (1,1,2500) do @echo abcdefghijklmnopqrstuvwxyz",true,300);
   String result="";for(int i=0;i<20&&total.get()<60000;i++)result=executor.readSession(id,100).toToolResult();
   result=executor.writeSessionInput(id,"echo INTERACTIVE_END_MARKER",true,200).toToolResult();
   for(int i=0;i<10&&!result.contains("INTERACTIVE_END_MARKER");i++)result+=executor.readSession(id,100).toToolResult();
   assertTrue("Full stream must reach local log listener",total.get()>20000);assertTrue(result.contains("INTERACTIVE_END_MARKER"));
   executor.writeSessionInput(id,"exit",true,100);
  }finally{executor.stopAllSessions();}
 }
}
