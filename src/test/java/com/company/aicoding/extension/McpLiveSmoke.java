package com.company.aicoding.extension;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

/** Explicit manual network smoke, never part of the offline unit suite. */
public final class McpLiveSmoke {
 public static void main(String[] args)throws Exception{
  ObjectMapper json=new ObjectMapper();JsonNode config=json.readTree(new File(args[0]));
  try(McpClient client=new McpClient(config)){
   JsonNode tools=json.readTree(client.list("deepwiki"));boolean available=false;
   for(JsonNode tool:tools){String name=tool.path("name").asText();System.out.println("TOOL "+name);if(name.equals("read_wiki_structure"))available=true;}
   if(!available)throw new AssertionError("Expected tool missing");
   ObjectNode call=json.createObjectNode().put("server","deepwiki").put("tool","read_wiki_structure");call.putObject("arguments").put("repoName","modelcontextprotocol/servers");
   String result=client.call(json.writeValueAsString(call));Files.write(new File(args[1]).toPath(),result.getBytes(StandardCharsets.UTF_8));
   if(result.startsWith("MCP工具报告失败")||result.length()<80)throw new AssertionError(result);
   System.out.println("RESULT "+result.substring(0,Math.min(1600,result.length())));System.out.println("PASS: actual MCP initialization, tools/list and tools/call");
  }
 }
}
