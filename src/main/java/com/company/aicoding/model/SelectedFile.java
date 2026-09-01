package com.company.aicoding.model;

import java.io.File;

public class SelectedFile {
    private final File file;
    private final String relativePath;
    private final String content;
    private final String charsetName;
    private final boolean utf8Bom;
    private final boolean newFileTarget;
    private final boolean readOnlyContext;

    public SelectedFile(File file, String relativePath, String content) {
        this(file, relativePath, content, "UTF-8", false);
    }

    public SelectedFile(File file, String relativePath, String content, String charsetName, boolean utf8Bom) {
        this(file, relativePath, content, charsetName, utf8Bom, false);
    }

    public SelectedFile(File file, String relativePath, String content, String charsetName, boolean utf8Bom,
                        boolean newFileTarget) {
        this(file, relativePath, content, charsetName, utf8Bom, newFileTarget, false);
    }

    public SelectedFile(File file, String relativePath, String content, String charsetName, boolean utf8Bom,
                        boolean newFileTarget, boolean readOnlyContext) {
        this.file = file;
        this.relativePath = relativePath;
        this.content = content;
        this.charsetName = charsetName == null || charsetName.trim().length() == 0 ? "UTF-8" : charsetName;
        this.utf8Bom = utf8Bom;
        this.newFileTarget = newFileTarget;
        this.readOnlyContext = readOnlyContext;
    }

    public File getFile() {
        return file;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public String getContent() {
        return content;
    }

    public String getCharsetName() {
        return charsetName;
    }

    public boolean hasUtf8Bom() {
        return utf8Bom;
    }

    public boolean isNewFileTarget() {
        return newFileTarget;
    }

    public boolean isReadOnlyContext() {
        return readOnlyContext;
    }
}
