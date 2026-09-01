package com.company.aicoding.session;

public class ProjectRecord {
    private String id;
    private String name;
    private String path;
    private long lastOpenedAt;

    public ProjectRecord() {
    }

    public ProjectRecord(String id, String name, String path, long lastOpenedAt) {
        this.id = id;
        this.name = name;
        this.path = path;
        this.lastOpenedAt = lastOpenedAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public long getLastOpenedAt() {
        return lastOpenedAt;
    }

    public void setLastOpenedAt(long lastOpenedAt) {
        this.lastOpenedAt = lastOpenedAt;
    }

    @Override
    public String toString() {
        return name == null || name.length() == 0 ? path : name;
    }
}
