package com.company.aicoding.apply;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;

public class BackupEntry {
    private final File originalFile;
    private final File backupFile;
    private final String relativePath;
    private final long backupTime;

    public BackupEntry(File originalFile, File backupFile, String relativePath, long backupTime) {
        this.originalFile = originalFile;
        this.backupFile = backupFile;
        this.relativePath = relativePath;
        this.backupTime = backupTime;
    }

    public File getOriginalFile() {
        return originalFile;
    }

    public File getBackupFile() {
        return backupFile;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public long getBackupTime() {
        return backupTime;
    }

    @Override
    public String toString() {
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(backupTime));
        return relativePath + "    " + time;
    }
}
