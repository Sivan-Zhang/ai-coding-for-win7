package com.company.aicoding.search;

import java.io.File;

public class SearchResult {
    private final File file;
    private final String relativePath;
    private final int score;

    public SearchResult(File file, String relativePath, int score) {
        this.file = file;
        this.relativePath = relativePath;
        this.score = score;
    }

    public File getFile() {
        return file;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public int getScore() {
        return score;
    }

    @Override
    public String toString() {
        return relativePath + "  score=" + score;
    }
}
