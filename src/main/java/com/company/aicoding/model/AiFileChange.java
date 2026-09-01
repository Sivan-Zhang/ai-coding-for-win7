package com.company.aicoding.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class AiFileChange {
    private String path;
    private String newContent;

    private List<AiFileEdit> edits = new ArrayList<AiFileEdit>();

    @JsonIgnore
    private File targetFile;

    @JsonIgnore
    private String originalContent;

    @JsonIgnore
    private String charsetName = "UTF-8";

    @JsonIgnore
    private boolean utf8Bom;

    @JsonIgnore
    private boolean newFile;

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getNewContent() {
        return newContent;
    }

    public void setNewContent(String newContent) {
        this.newContent = newContent;
    }

    public List<AiFileEdit> getEdits() {
        return edits;
    }

    public void setEdits(List<AiFileEdit> edits) {
        this.edits = edits == null ? new ArrayList<AiFileEdit>() : edits;
    }

    public File getTargetFile() {
        return targetFile;
    }

    public void setTargetFile(File targetFile) {
        this.targetFile = targetFile;
    }

    public String getOriginalContent() {
        return originalContent;
    }

    public void setOriginalContent(String originalContent) {
        this.originalContent = originalContent;
    }

    public String getCharsetName() {
        return charsetName;
    }

    public void setCharsetName(String charsetName) {
        this.charsetName = charsetName == null || charsetName.trim().length() == 0 ? "UTF-8" : charsetName;
    }

    public boolean hasUtf8Bom() {
        return utf8Bom;
    }

    public void setUtf8Bom(boolean utf8Bom) {
        this.utf8Bom = utf8Bom;
    }

    public boolean isNewFile() {
        return newFile;
    }

    public void setNewFile(boolean newFile) {
        this.newFile = newFile;
    }

    @Override
    public String toString() {
        return path == null ? "" : path;
    }
}
