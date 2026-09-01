package com.company.aicoding.session;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class ProjectStoreTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void storesProjectsAndConversationOutsideProjectDirectory() throws Exception {
        File storeDir = temporaryFolder.newFolder("store");
        File projectDir = temporaryFolder.newFolder("project");
        ProjectStore store = new ProjectStore(storeDir);

        ProjectRecord project = store.addOrUpdateProject(projectDir);
        ConversationMessage user = new ConversationMessage("user", "修改登录校验", 1L);
        user.setSelectedPaths(Arrays.asList("src/Login.java"));
        user.setAgentSteps(Arrays.asList("规划：modify", "第 1 轮：读取文件 [src/Login.java]"));
        user.setAgentTrace(Arrays.asList(
                new AgentTraceStep(0, "classifyIntent", "modify", "用户要求修改"),
                new AgentTraceStep(1, "readFiles", "[src/Login.java]", "已读取内容 120 字符")));
        store.appendMessage(project.getId(), user);
        store.saveConversationSummary(project.getId(), "- 用户目标：修改登录校验\n- AI 读取文件：src/Login.java");

        List<ProjectRecord> projects = store.loadProjects();
        List<ConversationMessage> messages = store.loadConversation(project.getId());
        String summary = store.loadConversationSummary(project.getId());

        assertEquals(1, projects.size());
        assertEquals(projectDir.getCanonicalPath(), projects.get(0).getPath());
        assertEquals(1, messages.size());
        assertEquals("修改登录校验", messages.get(0).getContent());
        assertEquals(Arrays.asList("规划：modify", "第 1 轮：读取文件 [src/Login.java]"),
                messages.get(0).getAgentSteps());
        assertEquals(2, messages.get(0).getAgentTrace().size());
        assertEquals("classifyIntent", messages.get(0).getAgentTrace().get(0).getAction());
        assertEquals("已读取内容 120 字符", messages.get(0).getAgentTrace().get(1).getResultSummary());
        assertTrue(summary.contains("修改登录校验"));
        assertTrue(summary.contains("src/Login.java"));
        assertTrue(new File(storeDir, "projects.json").isFile());
        assertTrue(!new File(projectDir, ".ai-coding-for-win7").exists());
    }

    @Test
    public void clearsConversationWithoutRemovingProjectRecord() throws Exception {
        File storeDir = temporaryFolder.newFolder("store-clear");
        File projectDir = temporaryFolder.newFolder("project-clear");
        ProjectStore store = new ProjectStore(storeDir);

        ProjectRecord project = store.addOrUpdateProject(projectDir);
        store.appendMessage(project.getId(), new ConversationMessage("user", "hello", 1L));
        store.saveConversationSummary(project.getId(), "summary");

        store.clearConversation(project.getId());

        assertEquals(1, store.loadProjects().size());
        assertEquals(0, store.loadConversation(project.getId()).size());
        assertEquals("", store.loadConversationSummary(project.getId()));
        assertTrue(projectDir.isDirectory());
    }

    @Test
    public void deletesProjectRecordAndStoredHistoryOnly() throws Exception {
        File storeDir = temporaryFolder.newFolder("store-delete");
        File projectDir = temporaryFolder.newFolder("project-delete");
        ProjectStore store = new ProjectStore(storeDir);

        ProjectRecord project = store.addOrUpdateProject(projectDir);
        store.appendMessage(project.getId(), new ConversationMessage("user", "hello", 1L));

        store.deleteProject(project.getId());

        assertEquals(0, store.loadProjects().size());
        assertEquals(0, store.loadConversation(project.getId()).size());
        assertTrue(projectDir.isDirectory());
    }

    @Test
    public void keepsMultipleConversationsIndependentWithinOneProject() throws Exception {
        File storeDir = temporaryFolder.newFolder("store-multi");
        File projectDir = temporaryFolder.newFolder("project-multi");
        ProjectStore store = new ProjectStore(storeDir);
        ProjectRecord project = store.addOrUpdateProject(projectDir);

        ConversationRecord first = store.createConversation(project.getId(), "First task");
        ConversationRecord second = store.createConversation(project.getId(), "Second task");
        store.saveConversation(project.getId(), first.getId(),
                Arrays.asList(new ConversationMessage("user", "first message", 1L)));
        store.saveConversationSummary(project.getId(), first.getId(), "first summary");
        store.saveConversation(project.getId(), second.getId(),
                Arrays.asList(new ConversationMessage("user", "second message", 2L)));
        store.saveConversationSummary(project.getId(), second.getId(), "second summary");

        assertNotEquals(first.getId(), second.getId());
        assertEquals(2, store.loadConversations(project.getId()).size());
        assertEquals("first message", store.loadConversation(project.getId(), first.getId()).get(0).getContent());
        assertEquals("second message", store.loadConversation(project.getId(), second.getId()).get(0).getContent());
        assertEquals("first summary", store.loadConversationSummary(project.getId(), first.getId()));
        assertEquals("second summary", store.loadConversationSummary(project.getId(), second.getId()));
    }

    @Test
    public void deletesConversationWithoutTouchingOtherConversation() throws Exception {
        File storeDir = temporaryFolder.newFolder("store-delete-conversation");
        File projectDir = temporaryFolder.newFolder("project-delete-conversation");
        ProjectStore store = new ProjectStore(storeDir);
        ProjectRecord project = store.addOrUpdateProject(projectDir);
        ConversationRecord first = store.createConversation(project.getId(), "First");
        ConversationRecord second = store.createConversation(project.getId(), "Second");
        store.saveConversation(project.getId(), first.getId(),
                Arrays.asList(new ConversationMessage("user", "first", 1L)));

        store.deleteConversation(project.getId(), first.getId());

        assertEquals(1, store.loadConversations(project.getId()).size());
        assertEquals(second.getId(), store.loadConversations(project.getId()).get(0).getId());
        assertEquals(0, store.loadConversation(project.getId(), first.getId()).size());
    }

    @Test
    public void archivesAndRestoresConversationWithoutLosingMessages() throws Exception {
        File storeDir = temporaryFolder.newFolder("store-archive-conversation");
        File projectDir = temporaryFolder.newFolder("project-archive-conversation");
        ProjectStore store = new ProjectStore(storeDir);
        ProjectRecord project = store.addOrUpdateProject(projectDir);
        ConversationRecord conversation = store.createConversation(project.getId(), "Archive me");
        store.saveConversation(project.getId(), conversation.getId(),
                Arrays.asList(new ConversationMessage("user", "keep this message", 1L)));

        store.archiveConversation(project.getId(), conversation.getId());

        assertEquals(0, store.loadConversations(project.getId()).size());
        assertEquals(1, store.loadArchivedConversations(project.getId()).size());
        assertEquals("keep this message", store.loadConversation(project.getId(), conversation.getId()).get(0).getContent());

        store.restoreConversation(project.getId(), conversation.getId());

        assertEquals(1, store.loadConversations(project.getId()).size());
        assertEquals(0, store.loadArchivedConversations(project.getId()).size());
    }

    @Test
    public void createsReplacementWhenDeletingLastConversation() throws Exception {
        File storeDir = temporaryFolder.newFolder("store-delete-last");
        File projectDir = temporaryFolder.newFolder("project-delete-last");
        ProjectStore store = new ProjectStore(storeDir);
        ProjectRecord project = store.addOrUpdateProject(projectDir);
        ConversationRecord only = store.createConversation(project.getId(), "Only");

        store.deleteConversation(project.getId(), only.getId());

        assertEquals(1, store.loadConversations(project.getId()).size());
        assertEquals(0, store.loadConversation(project.getId()).size());
        assertEquals("新对话", store.loadConversations(project.getId()).get(0).getTitle());
    }

    @Test
    public void migratesLegacySingleConversationIntoConversationList() throws Exception {
        File storeDir = temporaryFolder.newFolder("store-migration");
        File projectDir = temporaryFolder.newFolder("project-migration");
        ProjectStore store = new ProjectStore(storeDir);
        ProjectRecord project = store.addOrUpdateProject(projectDir);
        File legacyDir = new File(new File(storeDir, "projects"), project.getId());
        File legacyMessages = new File(legacyDir, "conversation.json");
        File legacySummary = new File(legacyDir, "summary.txt");
        new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(legacyMessages,
                Arrays.asList(new ConversationMessage("user", "legacy question", 10L)));
        Files.write(legacySummary.toPath(), "legacy summary".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        List<ConversationRecord> conversations = store.loadConversations(project.getId());

        assertEquals(1, conversations.size());
        assertTrue(conversations.get(0).getTitle().contains("legacy question"));
        assertEquals("legacy question", store.loadConversation(project.getId(),
                conversations.get(0).getId()).get(0).getContent());
        assertEquals("legacy summary", store.loadConversationSummary(project.getId(),
                conversations.get(0).getId()));
        assertFalse(legacyMessages.exists());
        assertFalse(legacySummary.exists());
    }
}
