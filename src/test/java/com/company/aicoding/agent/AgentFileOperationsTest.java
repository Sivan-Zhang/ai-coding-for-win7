package com.company.aicoding.agent;
import org.junit.*;import org.junit.rules.TemporaryFolder;import java.io.*;import java.nio.file.*;import java.util.*;import static org.junit.Assert.*;
public class AgentFileOperationsTest {
 @Rule public TemporaryFolder temp=new TemporaryFolder();
 private AgentAction action(String name,String...paths){AgentAction a=new AgentAction();a.setAction(name);a.setPaths(Arrays.asList(paths));return a;}
 @Test public void deleteIsRecoverableAndDoesNotOverwrite()throws Exception{
  File root=temp.newFolder("project");Files.write(new File(root,"old.txt").toPath(),"keep".getBytes("UTF-8"));AgentFileOperations tools=new AgentFileOperations();
  String result=tools.execute(root,action("deleteFile","old.txt"));assertFalse(new File(root,"old.txt").exists());
  String id=result.substring(result.indexOf("ID=")+3,result.indexOf("ID=")+39);
  assertTrue(tools.execute(root,action("listFileOperations")).contains(id));
  AgentAction restore=action("restoreFile");restore.setQuery(id);tools.execute(root,restore);assertEquals("keep",new String(Files.readAllBytes(new File(root,"old.txt").toPath()),"UTF-8"));
  try{tools.execute(root,restore);fail();}catch(IOException expected){}
 }
 @Test public void movesCopiesAndRejectsEscapeRootAndCollisions()throws Exception{
  File root=temp.newFolder("project");Files.write(new File(root,"a.txt").toPath(),new byte[]{1});AgentFileOperations tools=new AgentFileOperations();
  tools.execute(root,action("copyFile","a.txt","dir/b.txt"));assertTrue(new File(root,"a.txt").isFile());assertTrue(new File(root,"dir/b.txt").isFile());
  tools.execute(root,action("moveFile","a.txt","renamed.txt"));assertFalse(new File(root,"a.txt").exists());
  for(AgentAction a:Arrays.asList(action("deleteFile","../outside.txt"),action("deleteFile","."),action("deleteFile",".git/config"),action("copyFile","renamed.txt","dir/b.txt"))){try{tools.execute(root,a);fail(a.getPaths().toString());}catch(IOException expected){}}
  assertTrue(new File(root,"renamed.txt").isFile());
 }
 @Test public void directoryCopiesKeepContentAndCannotNestIntoSelf()throws Exception{
  File root=temp.newFolder("project");new File(root,"folder").mkdirs();Files.write(new File(root,"folder/a.txt").toPath(),new byte[]{2});AgentFileOperations tools=new AgentFileOperations();
  tools.execute(root,action("copyFile","folder","copy"));assertTrue(new File(root,"copy/a.txt").isFile());
  try{tools.execute(root,action("moveFile","folder","folder/sub"));fail();}catch(IOException expected){}
 }
}
