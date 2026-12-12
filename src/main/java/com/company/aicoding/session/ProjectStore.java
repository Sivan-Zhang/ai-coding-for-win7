package com.company.aicoding.session;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.company.aicoding.database.DatabaseSessionState;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class ProjectStore {
    public String conversationMode(String projectId,String conversationId){
        try{File file=new File(conversationDir(projectId,conversationId),"workspace-mode.txt");return file.isFile()&&"office".equals(new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8).trim())?"office":"coding";}catch(Exception ignored){return "coding";}
    }
    public void setConversationMode(String projectId,String conversationId,String mode)throws IOException{
        if(!"office".equals(mode)&&!"coding".equals(mode))throw new IOException("不支持的工作模式");
        ensureConversationDir(projectId,conversationId);Files.write(new File(conversationDir(projectId,conversationId),"workspace-mode.txt").toPath(),mode.getBytes(StandardCharsets.UTF_8));
    }
    private final File baseDir;
    private final File projectsFile;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ProjectStore() {
        this(new File(System.getProperty("user.home"), ".ai-coding-client"));
    }

    public ProjectStore(File baseDir) {
        this.baseDir = baseDir;
        this.projectsFile = new File(baseDir, "projects.json");
    }

    public List<ProjectRecord> loadProjects() {
        if (!projectsFile.isFile()) {
            return new ArrayList<ProjectRecord>();
        }
        try {
            List<ProjectRecord> projects = objectMapper.readValue(projectsFile,
                    new TypeReference<List<ProjectRecord>>() {
                    });
            sortProjects(projects);
            return projects;
        } catch (Exception ignored) {
            return new ArrayList<ProjectRecord>();
        }
    }

    // Keep the old default workspace as backing storage for unassigned conversations.
    public ProjectRecord recentProject() throws IOException {
        File directory = new File(baseDir, "workspaces/个人工作");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("无法打开最近对话目录");
        return addOrUpdateProject(directory);
    }

    public boolean isRecentProject(ProjectRecord project) {
        return new File(baseDir, "workspaces/个人工作").getAbsoluteFile()
                .equals(new File(project.getPath()).getAbsoluteFile());
    }

    public ConversationRecord moveConversation(String sourceId, String conversationId, String targetId)
            throws IOException {
        List<ConversationRecord> source = loadAllConversations(sourceId);
        ConversationRecord moving = source.stream()
                .filter(record -> conversationId.equals(record.getId()) && !record.isArchived())
                .findFirst().orElseThrow(() -> new IOException("对话已移动或删除，请刷新后重试。"));
        if (sourceId.equals(targetId)) return moving;
        List<ConversationRecord> target = loadAllConversations(targetId);
        Path from = conversationDir(sourceId, conversationId).toPath();
        Path to = conversationDir(targetId, conversationId).toPath();
        Files.createDirectories(to.getParent());
        Files.move(from, to);
        List<ConversationRecord> previousTarget = new ArrayList<>(target);
        target.add(moving);
        source.remove(moving);
        try {
            saveConversations(targetId, target);
            saveConversations(sourceId, source);
        } catch (IOException failure) {
            try {
                saveConversations(targetId, previousTarget);
            } catch (IOException rollback) {
                failure.addSuppressed(rollback);
            }
            try {
                Files.move(to, from);
            } catch (IOException rollback) {
                failure.addSuppressed(rollback);
            }
            throw failure;
        }
        return moving;
    }

    public ProjectRecord addOrUpdateProject(File projectDirectory) throws IOException {
        return addOrUpdateProject(projectDirectory, null);
    }

    public ProjectRecord addOrUpdateProject(File projectDirectory, String alias) throws IOException {
        File canonical = projectDirectory.getCanonicalFile();
        if (!canonical.isDirectory()) {
            throw new IOException("项目目录不存在：" + canonical.getAbsolutePath());
        }
        List<ProjectRecord> projects = loadProjects();
        String id = idForPath(canonical.getAbsolutePath());
        ProjectRecord record = null;
        for (ProjectRecord project : projects) {
            if (id.equals(project.getId())) {
                record = project;
                break;
            }
        }
        if (record == null) {
            record = new ProjectRecord(id, canonical.getName(), canonical.getAbsolutePath(), System.currentTimeMillis());
            projects.add(record);
        } else {
            record.setPath(canonical.getAbsolutePath());
            record.setLastOpenedAt(System.currentTimeMillis());
        }
        if (alias != null) record.setName(projectDisplayName(canonical, alias));
        saveProjects(projects);
        ensureProjectDir(id);
        return record;
    }

    public void renameProject(String projectId, String alias) throws IOException {
        List<ProjectRecord> projects = loadProjects();
        for (ProjectRecord project : projects) {
            if (projectId.equals(project.getId()) && !isRecentProject(project)) {
                project.setName(projectDisplayName(new File(project.getPath()), alias));
                saveProjects(projects);
                return;
            }
        }
        throw new IOException("项目已移除，请刷新后重试。");
    }

    private String projectDisplayName(File directory, String alias) {
        String name = alias.trim();
        return name.isEmpty() ? directory.getName() : name;
    }

    public List<ConversationMessage> loadConversation(String projectId) {
        ConversationRecord conversation = defaultConversation(projectId);
        return conversation == null ? new ArrayList<ConversationMessage>()
                : loadConversation(projectId, conversation.getId());
    }

    public List<ConversationRecord> loadConversations(String projectId) {
        return filterConversations(loadAllConversations(projectId), false);
    }

    public List<ConversationRecord> loadStartedConversations(String projectId) {
        List<ConversationRecord> conversations = loadConversations(projectId);
        conversations.removeIf(record -> {
            if (!"新对话".equals(record.getTitle())) return false;
            File messages = conversationMessagesFile(projectId, record.getId());
            return !messages.isFile() || (messages.length() <= 8 && loadConversation(projectId, record.getId()).isEmpty());
        });
        return conversations;
    }

    public List<ConversationRecord> loadArchivedConversations(String projectId) {
        return filterConversations(loadAllConversations(projectId), true);
    }

    public void archiveConversation(String projectId, String conversationId) throws IOException {
        updateConversationArchiveState(projectId, conversationId, System.currentTimeMillis());
    }

    public void restoreConversation(String projectId, String conversationId) throws IOException {
        updateConversationArchiveState(projectId, conversationId, 0L);
    }

    private List<ConversationRecord> loadAllConversations(String projectId) {
        migrateLegacyConversation(projectId);
        File file = conversationsIndexFile(projectId);
        if (!file.isFile()) {
            return new ArrayList<ConversationRecord>();
        }
        try {
            List<ConversationRecord> conversations = objectMapper.readValue(file,
                    new TypeReference<List<ConversationRecord>>() {
                    });
            sortConversations(conversations);
            return conversations;
        } catch (Exception ignored) {
            return new ArrayList<ConversationRecord>();
        }
    }

    private List<ConversationRecord> filterConversations(List<ConversationRecord> conversations, boolean archived) {
        List<ConversationRecord> filtered = new ArrayList<ConversationRecord>();
        for (ConversationRecord conversation : conversations) {
            if (conversation != null && conversation.isArchived() == archived) {
                filtered.add(conversation);
            }
        }
        sortConversations(filtered);
        return filtered;
    }

    public ConversationRecord createConversation(String projectId, String title) throws IOException {
        return createConversation(projectId, title, null);
    }

    public ConversationRecord createConversation(String projectId, String title, String mode) throws IOException {
        List<ConversationRecord> conversations = loadAllConversations(projectId);
        long now = System.currentTimeMillis();
        ConversationRecord conversation = new ConversationRecord(UUID.randomUUID().toString(),
                normalizeTitle(title), now, now);
        if (mode != null) setConversationMode(projectId, conversation.getId(), mode);
        else ensureConversationDir(projectId, conversation.getId());
        conversations.add(conversation);
        saveConversations(projectId, conversations);
        return conversation;
    }

    public void renameConversation(String projectId, String conversationId, String title) throws IOException {
        List<ConversationRecord> conversations = loadAllConversations(projectId);
        for (ConversationRecord conversation : conversations) {
            if (conversationId.equals(conversation.getId())) {
                conversation.setTitle(normalizeTitle(title));
                
                saveConversations(projectId, conversations);
                return;
            }
        }
    }

    public void deleteConversation(String projectId, String conversationId) throws IOException {
        List<ConversationRecord> conversations = loadAllConversations(projectId);
        ConversationRecord removed = null;
        for (ConversationRecord conversation : conversations) {
            if (conversationId != null && conversationId.equals(conversation.getId())) {
                removed = conversation;
                break;
            }
        }
        if (removed == null) {
            return;
        }
        conversations.remove(removed);
        File directory = conversationDir(projectId, removed.getId());
        if (directory.exists()) {
            deleteRecursive(directory);
        }
        if (filterConversations(conversations, false).isEmpty()) {
            long now = System.currentTimeMillis();
            conversations.add(new ConversationRecord(UUID.randomUUID().toString(), "新对话", now, now));
        }
        saveConversations(projectId, conversations);
        ensureConversationDir(projectId, conversations.get(0).getId());
    }

    public List<ConversationMessage> loadConversation(String projectId, String conversationId) {
        File file = conversationMessagesFile(projectId, conversationId);
        if (!file.isFile()) {
            return new ArrayList<ConversationMessage>();
        }
        try {
            return objectMapper.readValue(file, new TypeReference<List<ConversationMessage>>() {
            });
        } catch (Exception ignored) {
            return new ArrayList<ConversationMessage>();
        }
    }

    public void saveConversation(String projectId, List<ConversationMessage> messages) throws IOException {
        ConversationRecord conversation = requiredDefaultConversation(projectId);
        saveConversation(projectId, conversation.getId(), messages);
    }

    public void saveConversation(String projectId, String conversationId,
                                 List<ConversationMessage> messages) throws IOException {
        ensureConversationDir(projectId, conversationId);
        Path target = conversationMessagesFile(projectId, conversationId).toPath();
        Path pending = Files.createTempFile(target.getParent(), ".messages-", ".tmp");
        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(pending.toFile(), messages);
            try {
                Files.move(pending, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(pending, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(pending);
        }
        long lastMessageAt=0;for(ConversationMessage message:messages)lastMessageAt=Math.max(lastMessageAt,message.getTimestamp());
        touchConversation(projectId, conversationId,lastMessageAt);
    }

    public String loadConversationSummary(String projectId) {
        ConversationRecord conversation = defaultConversation(projectId);
        return conversation == null ? "" : loadConversationSummary(projectId, conversation.getId());
    }

    public String loadConversationSummary(String projectId, String conversationId) {
        File file = conversationSummaryFile(projectId, conversationId);
        if (!file.isFile()) {
            return "";
        }
        try {
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            return "";
        }
    }

    public void saveConversationSummary(String projectId, String summary) throws IOException {
        ConversationRecord conversation = requiredDefaultConversation(projectId);
        saveConversationSummary(projectId, conversation.getId(), summary);
    }

    public void saveConversationSummary(String projectId, String conversationId, String summary) throws IOException {
        ensureConversationDir(projectId, conversationId);
        Files.write(conversationSummaryFile(projectId, conversationId).toPath(),
                (summary == null ? "" : summary).getBytes(StandardCharsets.UTF_8));
    }

    public long loadContextCheckpoint(String projectId, String conversationId) {
        File file = new File(conversationDir(projectId, conversationId), "context-checkpoint.txt");
        if (!file.isFile()) return 0;
        try {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            return Long.parseLong(content.split("\\r?\\n", 2)[0].trim());
        } catch (IOException | NumberFormatException ignored) {
            return 0;
        }
    }

    public void saveContextCheckpoint(String projectId, String conversationId, long timestamp) throws IOException {
        saveContextCheckpoint(projectId, conversationId, timestamp, "");
    }

    public String loadCompactedContext(String projectId, String conversationId) {
        File file = new File(conversationDir(projectId, conversationId), "context-checkpoint.txt");
        if (!file.isFile()) return "";
        try {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            int newline = content.indexOf('\n');
            return newline < 0 ? "" : content.substring(newline + 1);
        } catch (IOException ignored) {
            return "";
        }
    }

    public void saveContextCheckpoint(String projectId, String conversationId, long timestamp, String summary) throws IOException {
        ensureConversationDir(projectId, conversationId);
        File file = new File(conversationDir(projectId, conversationId), "context-checkpoint.txt");
        java.nio.file.Path pending = Files.createTempFile(file.getParentFile().toPath(), ".context-", ".tmp");
        try {
            Files.write(pending, (timestamp + "\n" + summary).getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(pending, file.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(pending, file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    public DatabaseSessionState loadDatabaseSessionState(String projectId, String conversationId) {
        File file = databaseSessionStateFile(projectId, conversationId);
        if (!file.isFile()) {
            return new DatabaseSessionState();
        }
        try {
            return objectMapper.readValue(file, DatabaseSessionState.class);
        } catch (Exception ignored) {
            return new DatabaseSessionState();
        }
    }

    public void saveDatabaseSessionState(String projectId, String conversationId, DatabaseSessionState state)
            throws IOException {
        ensureConversationDir(projectId, conversationId);
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(databaseSessionStateFile(projectId, conversationId),
                state == null ? new DatabaseSessionState() : state);
    }

    public void appendMessage(String projectId, ConversationMessage message) throws IOException {
        ConversationRecord conversation = requiredDefaultConversation(projectId);
        List<ConversationMessage> messages = loadConversation(projectId, conversation.getId());
        messages.add(message);
        saveConversation(projectId, conversation.getId(), messages);
    }

    public void clearConversation(String projectId) throws IOException {
        ConversationRecord record = defaultConversation(projectId);
        if (record == null) {
            return;
        }
        File conversation = conversationMessagesFile(projectId, record.getId());
        File summary = conversationSummaryFile(projectId, record.getId());
        if (conversation.exists()) {
            Files.delete(conversation.toPath());
        }
        if (summary.exists()) {
            Files.delete(summary.toPath());
        }
    }

    public void deleteProject(String projectId) throws IOException {
        List<ProjectRecord> projects = loadProjects();
        List<ProjectRecord> kept = new ArrayList<ProjectRecord>();
        for (ProjectRecord project : projects) {
            if (!project.getId().equals(projectId)) {
                kept.add(project);
            }
        }
        saveProjects(kept);
        File dir = projectDir(projectId);
        if (dir.exists()) {
            deleteRecursive(dir);
        }
    }

    private void saveProjects(List<ProjectRecord> projects) throws IOException {
        if (!baseDir.isDirectory() && !baseDir.mkdirs()) {
            throw new IOException("无法创建配置目录：" + baseDir.getAbsolutePath());
        }
        sortProjects(projects);
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(projectsFile, projects);
    }

    public boolean projectsSortedByUpdate() {
        Path file = new File(baseDir, "project-order.txt").toPath();
        try {
            return "updated".equals(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).trim());
        } catch (IOException ignored) {
            return false;
        }
    }

    public void setProjectsSortedByUpdate(boolean enabled) throws IOException {
        Files.createDirectories(baseDir.toPath());
        Files.write(new File(baseDir, "project-order.txt").toPath(),
                (enabled ? "updated" : "manual").getBytes(StandardCharsets.UTF_8));
    }

    public synchronized void moveProject(String projectId, String targetId) throws IOException {
        List<ProjectRecord> projects = loadProjects();
        ProjectRecord moving = null;
        int target = -1;
        for (int index = 0; index < projects.size(); index++) {
            ProjectRecord project = projects.get(index);
            if (projectId.equals(project.getId())) moving = project;
            if (targetId.equals(project.getId())) target = index;
        }
        if (moving == null || target < 0 || projectId.equals(targetId)
                || isRecentProject(moving) || isRecentProject(projects.get(target))) return;
        projects.remove(moving);
        projects.add(target, moving);
        saveProjects(projects);
    }

    private void sortProjects(List<ProjectRecord> projects) {
        Collections.sort(projects, new Comparator<ProjectRecord>() {
            @Override
            public int compare(ProjectRecord left, ProjectRecord right) {
                return Boolean.compare("个人工作".equals(right.getName()), "个人工作".equals(left.getName()));
            }
        });
    }

    private void sortConversations(List<ConversationRecord> conversations) {
        Collections.sort(conversations, new Comparator<ConversationRecord>() {
            @Override
            public int compare(ConversationRecord left, ConversationRecord right) {
                return Long.compare(right.getUpdatedAt(), left.getUpdatedAt());
            }
        });
    }

    private void saveConversations(String projectId, List<ConversationRecord> conversations) throws IOException {
        ensureProjectDir(projectId);
        sortConversations(conversations);
        Path target = conversationsIndexFile(projectId).toPath();
        Path temporary = Files.createTempFile(target.getParent(), ".conversations-", ".tmp");
        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), conversations);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private ConversationRecord defaultConversation(String projectId) {
        List<ConversationRecord> conversations = loadConversations(projectId);
        if (!conversations.isEmpty()) {
            return conversations.get(0);
        }
        return null;
    }

    private ConversationRecord requiredDefaultConversation(String projectId) throws IOException {
        List<ConversationRecord> conversations = loadConversations(projectId);
        return conversations.isEmpty() ? createConversation(projectId, "新对话") : conversations.get(0);
    }

    private void touchConversation(String projectId, String conversationId,long lastMessageAt) throws IOException {
        List<ConversationRecord> conversations = loadAllConversations(projectId);
        for (ConversationRecord conversation : conversations) {
            if (conversationId.equals(conversation.getId())) {
                conversation.setUpdatedAt(lastMessageAt>0?lastMessageAt:conversation.getCreatedAt());
                saveConversations(projectId, conversations);
                return;
            }
        }
    }

    private void updateConversationArchiveState(String projectId, String conversationId, long archivedAt)
            throws IOException {
        List<ConversationRecord> conversations = loadAllConversations(projectId);
        for (ConversationRecord conversation : conversations) {
            if (conversationId != null && conversationId.equals(conversation.getId())) {
                conversation.setArchivedAt(archivedAt);
                conversation.setUpdatedAt(System.currentTimeMillis());
                saveConversations(projectId, conversations);
                return;
            }
        }
    }

    private String normalizeTitle(String title) {
        String value = title == null ? "" : title.replace('\r', ' ').replace('\n', ' ').trim();
        while (value.contains("  ")) {
            value = value.replace("  ", " ");
        }
        if (value.length() == 0) {
            return "新对话";
        }
        return value.length() > 36 ? value.substring(0, 36) + "..." : value;
    }

    private void migrateLegacyConversation(String projectId) {
        File legacyMessages = new File(projectDir(projectId), "conversation.json");
        File legacySummary = new File(projectDir(projectId), "summary.txt");
        File index = conversationsIndexFile(projectId);
        if (index.isFile() || (!legacyMessages.isFile() && !legacySummary.isFile())) {
            return;
        }
        try {
            List<ConversationMessage> messages = new ArrayList<ConversationMessage>();
            if (legacyMessages.isFile()) {
                messages = objectMapper.readValue(legacyMessages,
                        new TypeReference<List<ConversationMessage>>() {
                        });
            }
            long createdAt = messages.isEmpty() ? System.currentTimeMillis() : messages.get(0).getTimestamp();
            long updatedAt = messages.isEmpty() ? createdAt : messages.get(messages.size() - 1).getTimestamp();
            String title = "历史对话";
            for (ConversationMessage message : messages) {
                if ("user".equals(message.getRole()) && message.getContent() != null
                        && message.getContent().trim().length() > 0) {
                    title = normalizeTitle(message.getContent());
                    break;
                }
            }
            ConversationRecord record = new ConversationRecord("legacy", title, createdAt, updatedAt);
            ensureConversationDir(projectId, record.getId());
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(
                    conversationMessagesFile(projectId, record.getId()), messages);
            if (legacySummary.isFile()) {
                Files.copy(legacySummary.toPath(), conversationSummaryFile(projectId, record.getId()).toPath());
            }
            saveConversations(projectId, new ArrayList<ConversationRecord>(Collections.singletonList(record)));
            Files.deleteIfExists(legacyMessages.toPath());
            Files.deleteIfExists(legacySummary.toPath());
        } catch (Exception ignored) {
            // Keep the legacy files untouched when migration cannot complete.
        }
    }

    private File conversationsIndexFile(String projectId) {
        return new File(projectDir(projectId), "conversations.json");
    }

    private File conversationMessagesFile(String projectId, String conversationId) {
        return new File(conversationDir(projectId, conversationId), "messages.json");
    }

    private File conversationSummaryFile(String projectId, String conversationId) {
        return new File(conversationDir(projectId, conversationId), "summary.txt");
    }

    private File databaseSessionStateFile(String projectId, String conversationId) {
        return new File(conversationDir(projectId, conversationId), "database-session-state.json");
    }

    private File conversationDir(String projectId, String conversationId) {
        return new File(new File(projectDir(projectId), "conversations"), conversationId);
    }

    private File projectDir(String projectId) {
        return new File(new File(baseDir, "projects"), projectId);
    }

    private void ensureProjectDir(String projectId) throws IOException {
        File dir = projectDir(projectId);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("无法创建项目历史目录：" + dir.getAbsolutePath());
        }
    }

    private void ensureConversationDir(String projectId, String conversationId) throws IOException {
        ensureProjectDir(projectId);
        File dir = conversationDir(projectId, conversationId);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("无法创建对话历史目录：" + dir.getAbsolutePath());
        }
    }

    private void deleteRecursive(File file) throws IOException {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        Files.delete(file.toPath());
    }

    private String idForPath(String path) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(path.toLowerCase().getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder();
            for (byte b : hash) {
                builder.append(String.format("%02x", b & 0xFF));
            }
            return builder.toString();
        } catch (Exception e) {
            return Integer.toHexString(path.toLowerCase().hashCode());
        }
    }
}
