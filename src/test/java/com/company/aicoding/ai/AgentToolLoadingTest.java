package com.company.aicoding.ai;
import com.company.aicoding.config.AppConfig;import org.junit.Test;import java.util.*;import static org.junit.Assert.*;
public class AgentToolLoadingTest {
 private Set<String> names(OpenAiCompatibleClient.AgentSession session)throws Exception{
  java.lang.reflect.Field f=session.getClass().getDeclaredField("nativeTools");f.setAccessible(true);Set<String> result=new HashSet<>();
  for(Object item:(List<?>)f.get(session))result.add(String.valueOf(((Map<?,?>)((Map<?,?>)item).get("function")).get("name")));return result;
 }
 @Test public void loadsOnlyNeededCapabilitiesAndCanExpandLater()throws Exception{
  OpenAiCompatibleClient client=new OpenAiCompatibleClient(new AppConfig("http://localhost/v1","","qwen",30,.2,4096,true,0,0));
  OpenAiCompatibleClient.AgentSession session=client.startAgentSession("解释这个项目","");
  assertTrue(names(session).contains("enableTools"));assertFalse(names(session).contains("fetchWebPage"));assertFalse(names(session).contains("runCommand"));
  client.enableAgentTools(session,"web");assertTrue(names(session).contains("fetchWebPage"));assertFalse(names(session).contains("runCommand"));
  client.enableAgentTools(session,"terminal");assertTrue(names(session).contains("startInteractiveCommand"));assertTrue(names(session).contains("writeCommandInput"));
  assertTrue(names(client.startAgentSession("帮我删除 old.txt","")).contains("deleteFile"));
 }
}
