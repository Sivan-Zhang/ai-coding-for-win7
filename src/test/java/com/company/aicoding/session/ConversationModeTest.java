package com.company.aicoding.session;
import org.junit.Test;import java.nio.file.*;import static org.junit.Assert.*;
public class ConversationModeTest {
 @Test public void officeModePersistsWithoutChangingLegacyConversationIndex()throws Exception{
  Path root=Files.createTempDirectory("mode-store-");ProjectStore store=new ProjectStore(root.resolve("data").toFile());ProjectRecord project=store.addOrUpdateProject(Files.createDirectory(root.resolve("work")).toFile());ConversationRecord code=store.createConversation(project.getId(),"代码");ConversationRecord office=store.createConversation(project.getId(),"报告");
  assertEquals("coding",store.conversationMode(project.getId(),code.getId()));store.setConversationMode(project.getId(),office.getId(),"office");ProjectStore reload=new ProjectStore(root.resolve("data").toFile());assertEquals("office",reload.conversationMode(project.getId(),office.getId()));assertEquals("coding",reload.conversationMode(project.getId(),code.getId()));assertEquals(2,reload.loadConversations(project.getId()).size());
 }
}
