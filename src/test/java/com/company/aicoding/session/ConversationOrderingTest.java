package com.company.aicoding.session;
import org.junit.Test;import java.nio.file.*;import java.io.*;import java.util.*;import static org.junit.Assert.*;
public class ConversationOrderingTest {
 @Test public void savingViewedConversationDoesNotMoveItAboveNewerMessages()throws Exception{
  Path dir=Files.createTempDirectory("conversation-order-");ProjectStore store=new ProjectStore(dir.toFile());File work=dir.resolve("work").toFile();work.mkdirs();ProjectRecord project=store.addOrUpdateProject(work);ConversationRecord a=store.createConversation(project.getId(),"A"),b=store.createConversation(project.getId(),"B");
  ConversationMessage ma=new ConversationMessage();ma.setRole("user");ma.setContent("old");ma.setTimestamp(1000);ConversationMessage mb=new ConversationMessage();mb.setRole("user");mb.setContent("new");mb.setTimestamp(2000);
  store.saveConversation(project.getId(),a.getId(),Arrays.asList(ma));store.saveConversation(project.getId(),b.getId(),Arrays.asList(mb));assertEquals(b.getId(),store.loadConversations(project.getId()).get(0).getId());store.saveConversation(project.getId(),a.getId(),store.loadConversation(project.getId(),a.getId()));assertEquals(b.getId(),store.loadConversations(project.getId()).get(0).getId());assertEquals(1000,store.loadConversations(project.getId()).get(1).getUpdatedAt());
 }
}
