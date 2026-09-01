package com.company.aicoding.session;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.text.SimpleDateFormat;
import java.util.Date;

public class ConversationRecord {
    private String id;
    private String title;
    private long createdAt;
    private long updatedAt;
    private long archivedAt;

    public ConversationRecord() {
    }

    public ConversationRecord(String id, String title, long createdAt, long updatedAt) {
        this.id = id;
        this.title = title;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public long getArchivedAt() {
        return archivedAt;
    }

    public void setArchivedAt(long archivedAt) {
        this.archivedAt = archivedAt;
    }

    @JsonIgnore
    public boolean isArchived() {
        return archivedAt > 0L;
    }

    @Override
    public String toString() {
        String value = title == null || title.trim().length() == 0 ? "新对话" : title.trim();
        if (updatedAt <= 0L) {
            return value;
        }
        return value + "  " + new SimpleDateFormat("MM-dd HH:mm").format(new Date(updatedAt));
    }
}
