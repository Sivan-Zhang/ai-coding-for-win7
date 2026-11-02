package com.company.aicoding.agent;
import com.fasterxml.jackson.databind.*;import org.junit.*;import static org.junit.Assert.*;
public class AgentActionQueryTest {
 @Test public void acceptsStructuredOfficeArgumentsWithoutDoubleEscaping()throws Exception{ObjectMapper json=new ObjectMapper();AgentAction action=json.readValue("{\"action\":\"officeWrite\",\"query\":{\"operations\":[{\"op\":\"replaceText\",\"text\":\"中文标题\"}]}}",AgentAction.class);assertEquals("中文标题",json.readTree(action.getQuery()).path("operations").get(0).path("text").asText());}
 @Test public void preservesExistingTextQueryProtocol()throws Exception{AgentAction action=new ObjectMapper().readValue("{\"action\":\"searchText\",\"query\":\"ordinary keyword\"}",AgentAction.class);assertEquals("ordinary keyword",action.getQuery());}
}
