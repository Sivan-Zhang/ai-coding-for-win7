package com.company.aicoding.ui;

import com.company.aicoding.session.ConversationMessage;
import com.company.aicoding.session.ConversationRecord;
import com.company.aicoding.session.ProjectRecord;
import com.company.aicoding.session.ProjectStore;
import java.io.File;
import java.nio.file.Files;
import java.util.Collections;

public final class OfficeNavigationSmoke {
    public static void main(String[] args) throws Exception {
        File root = Files.createTempDirectory("office-navigation-").toFile();
        ProjectStore store = new ProjectStore(new File(root, "data"));
        ProjectRecord recent = store.recentProject();
        File a = new File(root, "Project A");
        File b = new File(root, "Project B");
        Files.createDirectories(a.toPath());
        Files.createDirectories(b.toPath());
        ProjectRecord first = store.addOrUpdateProject(a);
        ProjectRecord second = store.addOrUpdateProject(b);
        if (!store.isRecentProject(recent) || store.isRecentProject(first)) throw new AssertionError("Invalid recent grouping");
        ConversationRecord chat = store.createConversation(recent.getId(), "Example", "office");
        store.saveConversation(recent.getId(), chat.getId(),
                Collections.singletonList(new ConversationMessage("user", "Example", 1L)));
        store.saveContextCheckpoint(recent.getId(), chat.getId(), 1L, "Summary");
        ProjectRecord[] stops = {first, second, recent};
        ProjectRecord previous = recent;
        for (ProjectRecord next : stops) {
            store.moveConversation(previous.getId(), chat.getId(), next.getId());
            if (!store.loadStartedConversations(previous.getId()).isEmpty()
                    || store.loadStartedConversations(next.getId()).size() != 1
                    || !"Example".equals(store.loadConversation(next.getId(), chat.getId()).get(0).getContent())
                    || !"Summary".equals(store.loadCompactedContext(next.getId(), chat.getId()))
                    || !"office".equals(store.conversationMode(next.getId(), chat.getId()))) {
                throw new AssertionError("Conversation data did not follow the move");
            }
            previous = next;
        }
        System.out.println("Verified: Recent -> project A -> project B -> Recent.");
    }
}
