package com.company.aicoding.apply;

import com.company.aicoding.model.AiFileChange;

import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.text.ParseException;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BackupService {
    private final File backupBaseDir;

    public BackupService() {
        this(new File(new File(System.getProperty("user.home"), ".ai-coding-client"), "backups"));
    }

    public BackupService(File backupBaseDir) {
        this.backupBaseDir = backupBaseDir;
    }

    public void applyChanges(List<AiFileChange> changes) throws IOException {
        for (AiFileChange change : changes) {
            applyChange(change);
        }
    }

    public File applyChange(AiFileChange change) throws IOException {
        File target = change.getTargetFile();
        if (target == null) {
            throw new IOException("当前修改未绑定目标文件：" + change.getPath());
        }
        if (target.exists() && !target.isFile()) {
            throw new IOException("目标文件不存在：" + change.getPath());
        }

        if (target.exists()) {
            byte[] current = Files.readAllBytes(target.toPath());
            // Re-applying an already saved preview is harmless; never overwrite divergent content.
            if (Arrays.equals(current, encode(change))) return null;
            if (change.isNewFile() && current.length != 0) {
                throw new IOException("目标文件在预览后已存在且包含不同内容，未覆盖：" + change.getPath()
                        + "。请重新读取文件后生成修改；当前预览仍保留。");
            }
            if (!change.isNewFile() && change.getOriginalContent() != null
                    && !Arrays.equals(current, encodeOriginal(change))) {
                throw new IOException("文件在预览后已被修改，未覆盖：" + change.getPath()
                        + "。请重新读取后生成修改；当前预览仍保留。");
            }
        }

        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("无法创建目标目录：" + parent.getAbsolutePath());
        }
        File backup = target.isFile() ? createBackup(target) : null;
        Files.write(target.toPath(), encode(change));
        return backup;
    }

    private byte[] encode(AiFileChange change) throws IOException {
        Charset charset;
        try {
            charset = Charset.forName(change.getCharsetName());
        } catch (Exception e) {
            charset = StandardCharsets.UTF_8;
        }

        byte[] contentBytes = change.getNewContent().getBytes(charset);
        if (change.hasUtf8Bom() && StandardCharsets.UTF_8.name().equalsIgnoreCase(charset.name())) {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            outputStream.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            outputStream.write(contentBytes);
            return outputStream.toByteArray();
        }
        return contentBytes;
    }

    private byte[] encodeOriginal(AiFileChange change) throws IOException {
        Charset charset;
        try {
            charset = Charset.forName(change.getCharsetName());
        } catch (Exception e) {
            charset = StandardCharsets.UTF_8;
        }
        byte[] contentBytes = change.getOriginalContent().getBytes(charset);
        if (change.hasUtf8Bom() && StandardCharsets.UTF_8.name().equalsIgnoreCase(charset.name())) {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            outputStream.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            outputStream.write(contentBytes);
            return outputStream.toByteArray();
        }
        return contentBytes;
    }

    public File createBackup(File target) throws IOException {
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
        File backupDir = backupDirectory(target.getCanonicalFile());
        if (!backupDir.isDirectory() && !backupDir.mkdirs()) {
            throw new IOException("无法创建备份目录：" + backupDir.getAbsolutePath());
        }
        File backup = nextBackupFile(backupDir, target.getName(), timestamp);
        Files.copy(target.toPath(), backup.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
        writeMetadata(backup, target.getCanonicalFile());
        return backup;
    }

    private File nextBackupFile(File backupDir, String targetName, String timestamp) {
        File backup = new File(backupDir, targetName + ".ai." + timestamp + ".bak");
        if (!backup.exists()) {
            return backup;
        }

        for (int index = 1; index < 1000; index++) {
            File candidate = new File(backupDir, targetName + ".ai." + timestamp + "." + index + ".bak");
            if (!candidate.exists()) {
                return candidate;
            }
        }
        return new File(backupDir, targetName + ".ai." + timestamp + "." + System.currentTimeMillis() + ".bak");
    }

    public File restoreLatestBackup(AiFileChange change) throws IOException {
        File target = change.getTargetFile();
        if (target == null) {
            throw new IOException("当前修改未绑定目标文件。");
        }

        File backup = findLatestBackup(target);
        if (backup == null) {
            throw new IOException("未找到备份文件：" + target.getName() + ".ai.*.bak");
        }

        Files.copy(backup.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        return backup;
    }

    public File restoreBackup(BackupEntry entry) throws IOException {
        if (entry == null) {
            throw new IOException("未选择备份。");
        }
        Files.copy(entry.getBackupFile().toPath(), entry.getOriginalFile().toPath(),
                StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        return entry.getBackupFile();
    }

    public List<BackupEntry> findBackups(File projectRoot) throws IOException {
        List<BackupEntry> result = new ArrayList<BackupEntry>();
        File canonicalRoot = projectRoot.getCanonicalFile();
        collectCentralBackups(canonicalRoot, result);
        collectBackups(canonicalRoot, canonicalRoot, result, new HashSet<String>());
        result.sort(new Comparator<BackupEntry>() {
            @Override
            public int compare(BackupEntry left, BackupEntry right) {
                return Long.compare(right.getBackupTime(), left.getBackupTime());
            }
        });
        return result;
    }

    public int deleteCentralBackups(File projectRoot) throws IOException {
        if (projectRoot == null || !backupBaseDir.isDirectory()) {
            return 0;
        }
        int deleted = 0;
        File canonicalRoot = projectRoot.getCanonicalFile();
        File[] directories = backupBaseDir.listFiles();
        if (directories == null) {
            return 0;
        }
        for (File directory : directories) {
            if (!directory.isDirectory()) {
                continue;
            }
            File[] backups = directory.listFiles(new FileFilter() {
                @Override
                public boolean accept(File file) {
                    return file.isFile() && file.getName().endsWith(".bak");
                }
            });
            if (backups == null) {
                continue;
            }
            for (File backup : backups) {
                BackupEntry entry = toCentralBackupEntry(canonicalRoot, backup.getCanonicalFile());
                if (entry == null) {
                    continue;
                }
                File metadata = metadataFile(backup);
                Files.deleteIfExists(backup.toPath());
                Files.deleteIfExists(metadata.toPath());
                deleted++;
            }
            removeDirectoryIfEmpty(directory);
        }
        removeDirectoryIfEmpty(backupBaseDir);
        return deleted;
    }

    private void collectCentralBackups(File projectRoot, List<BackupEntry> result) throws IOException {
        if (!backupBaseDir.isDirectory()) {
            return;
        }
        File[] directories = backupBaseDir.listFiles();
        if (directories == null) {
            return;
        }
        for (File directory : directories) {
            if (!directory.isDirectory()) {
                continue;
            }
            File[] backups = directory.listFiles(new FileFilter() {
                @Override
                public boolean accept(File file) {
                    return file.isFile() && file.getName().endsWith(".bak");
                }
            });
            if (backups == null) {
                continue;
            }
            for (File backup : backups) {
                BackupEntry entry = toCentralBackupEntry(projectRoot, backup.getCanonicalFile());
                if (entry != null) {
                    result.add(entry);
                }
            }
        }
    }

    private BackupEntry toCentralBackupEntry(File root, File backupFile) throws IOException {
        File original = readOriginalFile(backupFile);
        if (original == null) {
            return null;
        }
        String originalPath = original.getPath();
        String rootPath = root.getPath();
        if (!originalPath.equals(rootPath) && !originalPath.startsWith(rootPath + File.separator)) {
            return null;
        }
        String relativePath = root.toURI().relativize(original.toURI()).getPath();
        String prefix = original.getName() + ".ai.";
        return new BackupEntry(original, backupFile, relativePath, backupTime(backupFile, prefix));
    }

    private void collectBackups(File root, File directory, List<BackupEntry> result,
                                Set<String> visitedDirectories) throws IOException {
        File canonicalDirectory = directory.getCanonicalFile();
        if (!visitedDirectories.add(canonicalDirectory.getPath())) {
            return;
        }
        File[] files = directory.listFiles();
        if (files == null) {
            return;
        }

        for (File file : files) {
            File canonicalFile = file.getCanonicalFile();
            String path = canonicalFile.getPath();
            String rootPath = root.getPath();
            if (!path.equals(rootPath) && !path.startsWith(rootPath + File.separator)) {
                continue;
            }
            if (canonicalFile.isDirectory()) {
                if (!shouldSkipBackupScanDirectory(root, canonicalFile)) {
                    collectBackups(root, canonicalFile, result, visitedDirectories);
                }
            } else {
                BackupEntry entry = toBackupEntry(root, canonicalFile);
                if (entry != null) {
                    result.add(entry);
                }
            }
        }
    }

    private boolean shouldSkipBackupScanDirectory(File root, File directory) {
        if (directory.equals(root)) {
            return false;
        }
        if (Files.isSymbolicLink(directory.toPath())) {
            return true;
        }
        String name = directory.getName().toLowerCase(java.util.Locale.ENGLISH);
        return ".git".equals(name) || ".svn".equals(name) || ".idea".equals(name)
                || ".gradle".equals(name) || ".mvn".equals(name)
                || "node_modules".equals(name) || "target".equals(name)
                || "build".equals(name) || "dist".equals(name) || "out".equals(name)
                || "logs".equals(name);
    }

    private BackupEntry toBackupEntry(File root, File backupFile) throws IOException {
        String name = backupFile.getName();
        int marker = name.lastIndexOf(".ai.");
        if (marker <= 0 || !name.endsWith(".bak")) {
            return null;
        }

        String originalName = name.substring(0, marker);
        String timestampPart = name.substring(marker + 4, name.length() - 4);
        String timestamp = timestampPart;
        int suffixMarker = timestampPart.indexOf('.');
        if (suffixMarker >= 0) {
            timestamp = timestampPart.substring(0, suffixMarker);
        }
        if (timestamp.length() != "yyyyMMdd_HHmmss".length()) {
            return null;
        }

        File original = new File(backupFile.getParentFile(), originalName).getCanonicalFile();
        String originalPath = original.getPath();
        String rootPath = root.getPath();
        if (!originalPath.equals(rootPath) && !originalPath.startsWith(rootPath + File.separator)) {
            return null;
        }

        String relativePath = root.toURI().relativize(original.toURI()).getPath();
        return new BackupEntry(original, backupFile, relativePath, parseBackupTime(timestamp, backupFile.lastModified()));
    }

    private long parseBackupTime(String timestamp, long defaultTime) {
        try {
            return new SimpleDateFormat("yyyyMMdd_HHmmss").parse(timestamp).getTime();
        } catch (ParseException e) {
            return defaultTime;
        }
    }

    public File findLatestBackup(final File target) {
        File centralBackup = findLatestCentralBackup(target);
        if (centralBackup != null) {
            return centralBackup;
        }
        File parent = target.getParentFile();
        if (parent == null || !parent.isDirectory()) {
            return null;
        }

        final String prefix = target.getName() + ".ai.";
        File[] backups = parent.listFiles(new FileFilter() {
            @Override
            public boolean accept(File file) {
                return file.isFile() && file.getName().startsWith(prefix) && file.getName().endsWith(".bak");
            }
        });
        if (backups == null || backups.length == 0) {
            return null;
        }

        Arrays.sort(backups, new Comparator<File>() {
            @Override
            public int compare(File left, File right) {
                int timeCompare = Long.compare(backupTime(right, prefix), backupTime(left, prefix));
                if (timeCompare != 0) {
                    return timeCompare;
                }
                int sequenceCompare = Integer.compare(backupSequence(right, prefix), backupSequence(left, prefix));
                if (sequenceCompare != 0) {
                    return sequenceCompare;
                }
                return right.getName().compareTo(left.getName());
            }
        });
        return backups[0];
    }

    private File findLatestCentralBackup(File target) {
        try {
            File canonicalTarget = target.getCanonicalFile();
            File directory = backupDirectory(canonicalTarget);
            if (!directory.isDirectory()) {
                return null;
            }
            final String prefix = canonicalTarget.getName() + ".ai.";
            File[] backups = directory.listFiles(new FileFilter() {
                @Override
                public boolean accept(File file) {
                    return file.isFile() && file.getName().startsWith(prefix) && file.getName().endsWith(".bak");
                }
            });
            if (backups == null || backups.length == 0) {
                return null;
            }
            Arrays.sort(backups, new Comparator<File>() {
                @Override
                public int compare(File left, File right) {
                    int timeCompare = Long.compare(backupTime(right, prefix), backupTime(left, prefix));
                    if (timeCompare != 0) {
                        return timeCompare;
                    }
                    int sequenceCompare = Integer.compare(backupSequence(right, prefix), backupSequence(left, prefix));
                    if (sequenceCompare != 0) {
                        return sequenceCompare;
                    }
                    return right.getName().compareTo(left.getName());
                }
            });
            return backups[0];
        } catch (IOException ignored) {
            return null;
        }
    }

    private File backupDirectory(File canonicalTarget) throws IOException {
        return new File(backupBaseDir, sha1(canonicalTarget.getPath()));
    }

    private void writeMetadata(File backup, File original) throws IOException {
        Files.write(metadataFile(backup).toPath(), original.getPath().getBytes(StandardCharsets.UTF_8));
    }

    private File readOriginalFile(File backup) throws IOException {
        File metadata = metadataFile(backup);
        if (!metadata.isFile()) {
            return null;
        }
        String path = new String(Files.readAllBytes(metadata.toPath()), StandardCharsets.UTF_8).trim();
        return path.length() == 0 ? null : new File(path).getCanonicalFile();
    }

    private File metadataFile(File backup) {
        return new File(backup.getParentFile(), backup.getName() + ".meta");
    }

    private void removeDirectoryIfEmpty(File directory) throws IOException {
        File[] files = directory.listFiles();
        if (files != null && files.length == 0) {
            Files.deleteIfExists(directory.toPath());
        }
    }

    private String sha1(String value) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(value.toLowerCase().getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder();
            for (byte b : hash) {
                builder.append(String.format("%02x", b & 0xFF));
            }
            return builder.toString();
        } catch (Exception ex) {
            throw new IOException("无法计算备份路径标识", ex);
        }
    }

    private long backupTime(File backup, String prefix) {
        String timestamp = backupTimestampPart(backup, prefix);
        if (timestamp == null) {
            return Long.MIN_VALUE;
        }
        try {
            return new SimpleDateFormat("yyyyMMdd_HHmmss").parse(timestamp).getTime();
        } catch (ParseException e) {
            return Long.MIN_VALUE;
        }
    }

    private int backupSequence(File backup, String prefix) {
        String name = backup.getName();
        String marker = middleBackupName(name, prefix);
        if (marker == null) {
            return 0;
        }
        int suffixMarker = marker.indexOf('.');
        if (suffixMarker < 0) {
            return 0;
        }
        try {
            return Integer.parseInt(marker.substring(suffixMarker + 1));
        } catch (Exception e) {
            return 0;
        }
    }

    private String backupTimestampPart(File backup, String prefix) {
        String marker = middleBackupName(backup.getName(), prefix);
        if (marker == null) {
            return null;
        }
        int suffixMarker = marker.indexOf('.');
        String timestamp = suffixMarker >= 0 ? marker.substring(0, suffixMarker) : marker;
        return timestamp.length() == "yyyyMMdd_HHmmss".length() ? timestamp : null;
    }

    private String middleBackupName(String name, String prefix) {
        if (!name.startsWith(prefix) || !name.endsWith(".bak")) {
            return null;
        }
        return name.substring(prefix.length(), name.length() - 4);
    }
}
