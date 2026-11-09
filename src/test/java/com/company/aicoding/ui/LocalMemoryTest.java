package com.company.aicoding.ui;
import org.junit.Test;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;
public class LocalMemoryTest {
 @Test public void candidatesRequireConfirmationAndRespectSwitches()throws Exception{
  String old=System.getProperty("user.home");Path home=Files.createTempDirectory("memory-test-");
  try{System.setProperty("user.home",home.toString());Path folder=home.resolve(".ai-coding-client/memory");Files.createDirectories(folder);
   LocalMemory.considerUserMessage("以后请用中文回答");assertTrue(LocalMemory.candidates().isEmpty());
   Files.write(folder.resolve("enabled"),new byte[]{1});
   LocalMemory.considerUserMessage("以后请用中文回答。我的密码是12345678，请记住。");assertEquals(1,LocalMemory.candidates().size());assertEquals("",LocalMemory.context());
   String candidate=LocalMemory.candidates().get(0);LocalMemory.considerUserMessage(candidate);assertEquals(1,LocalMemory.candidates().size());
   LocalMemory.accept(candidate);assertTrue(LocalMemory.context().contains(candidate));assertTrue(LocalMemory.candidates().isEmpty());
   Files.write(folder.resolve("auto-disabled"),new byte[]{1});LocalMemory.considerUserMessage("我负责项目管理工作");assertTrue(LocalMemory.candidates().isEmpty());
   Files.delete(folder.resolve("enabled"));assertEquals("",LocalMemory.context());assertTrue(Files.exists(folder.resolve("personal.txt")));
  }finally{System.setProperty("user.home",old);}
 }
}
