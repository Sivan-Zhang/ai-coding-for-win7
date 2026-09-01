package com.company.aicoding.project;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class FileNode {
    private final File file;
    private final String relativePath;
    private final boolean directory;
    private final List<FileNode> children = new ArrayList<FileNode>();
    private boolean selected;

    public FileNode(File file, String relativePath, boolean directory) {
        this.file = file;
        this.relativePath = relativePath;
        this.directory = directory;
    }

    public File getFile() {
        return file;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public boolean isDirectory() {
        return directory;
    }

    public List<FileNode> getChildren() {
        return children;
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public void addChild(FileNode child) {
        children.add(child);
    }

    @Override
    public String toString() {
        if (relativePath == null || relativePath.length() == 0) {
            return file.getName().length() == 0 ? file.getAbsolutePath() : file.getName();
        }
        return file.getName();
    }
}
