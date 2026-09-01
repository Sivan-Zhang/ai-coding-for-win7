package com.company.aicoding.project;

import java.io.File;

public class EditableFile {
    private final File file;
    private final String relativePath;
    private final String content;
    private final String charsetName;
    private final boolean utf8Bom;

    public EditableFile(File file, String relativePath, String content, String charsetName, boolean utf8Bom) {
        this.file = file;
        this.relativePath = relativePath;
        this.content = content;
        this.charsetName = charsetName;
        this.utf8Bom = utf8Bom;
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
}
