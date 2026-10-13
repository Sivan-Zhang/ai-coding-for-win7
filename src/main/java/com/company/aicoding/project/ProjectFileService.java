package com.company.aicoding.project;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class ProjectFileService {
    public File createFolder(File projectRoot, File parentDirectory, String folderName) throws IOException {
        File parent = canonicalDirectory(projectRoot, parentDirectory);
        validateSimpleName(folderName, "文件夹名");
        File folder = new File(parent, folderName).getCanonicalFile();
        FileContextReader.ensureInsideRoot(projectRoot.getCanonicalFile(), folder);
        if (folder.exists()) {
            throw new IOException("文件夹已存在：" + folderName);
        }
        if (!folder.mkdir()) {
            throw new IOException("创建文件夹失败：" + folderName);
        }
        return folder;
    }

    public File createFile(File projectRoot, File parentDirectory, String fileName) throws IOException {
        File parent = canonicalDirectory(projectRoot, parentDirectory);
        validateSimpleName(fileName, "文件名");
        File file = new File(parent, fileName).getCanonicalFile();
        File canonicalRoot = projectRoot.getCanonicalFile();
        FileContextReader.ensureInsideRoot(canonicalRoot, file);
        if (file.exists()) {
            throw new IOException("文件已存在：" + fileName);
        }
        if (!file.createNewFile()) {
            throw new IOException("创建文件失败：" + fileName);
        }
        return file;
    }

    public File rename(File projectRoot, File source, String newName) throws IOException {
        validateSimpleName(newName, "名称");
        File canonicalRoot = projectRoot.getCanonicalFile();
        File canonicalSource = source.getCanonicalFile();
        FileContextReader.ensureInsideRoot(canonicalRoot, canonicalSource);
        File target = new File(canonicalSource.getParentFile(), newName).getCanonicalFile();
        FileContextReader.ensureInsideRoot(canonicalRoot, target);
        if (target.exists()) {
            throw new IOException("目标名称已存在：" + newName);
        }
        Files.move(canonicalSource.toPath(), target.toPath());
        return target;
    }

    public File importFile(File projectRoot, File source, File targetDirectory) throws IOException {
        File directory = canonicalDirectory(projectRoot, targetDirectory);
        if (!source.isFile()) throw new IOException("请拖入文件，暂不支持外部文件夹：" + source.getName());
        File target = nextAvailableTarget(directory, source.getName()).getCanonicalFile();
        FileContextReader.ensureInsideRoot(projectRoot.getCanonicalFile(), target);
        Files.copy(source.toPath(), target.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
        return target;
    }

    public File copyToDirectory(File projectRoot, File source, File targetDirectory) throws IOException {
        File canonicalRoot = projectRoot.getCanonicalFile();
        File canonicalSource = source.getCanonicalFile();
        File canonicalTargetDirectory = canonicalDirectory(projectRoot, targetDirectory);
        FileContextReader.ensureInsideRoot(canonicalRoot, canonicalSource);
        if (!canonicalSource.exists()) {
            throw new IOException("源文件不存在。");
        }
        File target = nextAvailableTarget(canonicalTargetDirectory, canonicalSource.getName()).getCanonicalFile();
        FileContextReader.ensureInsideRoot(canonicalRoot, target);
        if (canonicalSource.isDirectory()) {
            copyDirectory(canonicalSource, target);
        } else {
            Files.copy(canonicalSource.toPath(), target.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
        }
        return target;
    }

    public File moveToDirectory(File projectRoot, File source, File targetDirectory) throws IOException {
        File canonicalRoot = projectRoot.getCanonicalFile();
        File canonicalSource = source.getCanonicalFile();
        File canonicalTargetDirectory = canonicalDirectory(projectRoot, targetDirectory);
        FileContextReader.ensureInsideRoot(canonicalRoot, canonicalSource);
        if (!canonicalSource.exists()) {
            throw new IOException("源文件不存在。");
        }
        if (canonicalSource.equals(canonicalTargetDirectory)) {
            return canonicalSource;
        }
        if (canonicalSource.isDirectory()) {
            String sourcePath = canonicalSource.getPath();
            String targetPath = canonicalTargetDirectory.getPath();
            if (targetPath.startsWith(sourcePath + File.separator)) {
                throw new IOException("不能把文件夹移动到它自己的子目录中。");
            }
        }
        File target = new File(canonicalTargetDirectory, canonicalSource.getName()).getCanonicalFile();
        FileContextReader.ensureInsideRoot(canonicalRoot, target);
        if (target.exists()) {
            throw new IOException("目标位置已存在同名文件或文件夹：" + target.getName());
        }
        Files.move(canonicalSource.toPath(), target.toPath());
        return target;
    }

    public void delete(File projectRoot, File source) throws IOException {
        File canonicalRoot = projectRoot.getCanonicalFile();
        File canonicalSource = source.getCanonicalFile();
        FileContextReader.ensureInsideRoot(canonicalRoot, canonicalSource);
        if (canonicalSource.equals(canonicalRoot)) {
            throw new IOException("不能删除项目根目录。");
        }
        deleteRecursive(canonicalSource);
    }

    public EditableFile readEditableFile(File projectRoot, File file, long maxFileBytes) throws IOException {
        File canonicalRoot = projectRoot.getCanonicalFile();
        File canonicalFile = file.getCanonicalFile();
        FileContextReader.ensureInsideRoot(canonicalRoot, canonicalFile);
        if (!canonicalFile.isFile()) {
            throw new IOException("请选择文件。");
        }
        DecodedFile decoded = decode(Files.readAllBytes(canonicalFile.toPath()));
        String relativePath = canonicalRoot.toURI().relativize(canonicalFile.toURI()).getPath();
        return new EditableFile(canonicalFile, relativePath, decoded.content,
                decoded.charset.name(), decoded.utf8Bom);
    }

    public void saveEditableFile(File projectRoot, EditableFile editableFile, String newContent) throws IOException {
        File canonicalRoot = projectRoot.getCanonicalFile();
        File target = editableFile.getFile().getCanonicalFile();
        FileContextReader.ensureInsideRoot(canonicalRoot, target);
        Files.write(target.toPath(), encode(newContent, editableFile.getCharsetName(), editableFile.hasUtf8Bom()));
    }

    public File effectiveDirectory(File projectRoot, File selectedFileOrDirectory) throws IOException {
        if (selectedFileOrDirectory == null) {
            return projectRoot.getCanonicalFile();
        }
        File canonical = selectedFileOrDirectory.getCanonicalFile();
        FileContextReader.ensureInsideRoot(projectRoot.getCanonicalFile(), canonical);
        return canonical.isDirectory() ? canonical : canonical.getParentFile();
    }

    private File canonicalDirectory(File projectRoot, File directory) throws IOException {
        File canonicalRoot = projectRoot.getCanonicalFile();
        File canonicalDirectory = (directory == null ? canonicalRoot : directory.getCanonicalFile());
        FileContextReader.ensureInsideRoot(canonicalRoot, canonicalDirectory);
        if (!canonicalDirectory.isDirectory()) {
            throw new IOException("目标位置不是文件夹。");
        }
        return canonicalDirectory;
    }

    private File nextAvailableTarget(File directory, String originalName) {
        File target = new File(directory, originalName);
        if (!target.exists()) {
            return target;
        }
        String baseName = originalName;
        String extension = "";
        int dot = originalName.lastIndexOf('.');
        if (dot > 0) {
            baseName = originalName.substring(0, dot);
            extension = originalName.substring(dot);
        }
        for (int index = 1; index < 1000; index++) {
            File candidate = new File(directory, baseName + " - copy" + (index == 1 ? "" : " " + index) + extension);
            if (!candidate.exists()) {
                return candidate;
            }
        }
        return new File(directory, baseName + " - copy " + System.currentTimeMillis() + extension);
    }

    private void copyDirectory(File source, File target) throws IOException {
        if (!target.mkdir()) {
            throw new IOException("复制文件夹失败：" + source.getName());
        }
        File[] children = source.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            File childTarget = new File(target, child.getName());
            if (child.isDirectory()) {
                copyDirectory(child, childTarget);
            } else {
                Files.copy(child.toPath(), childTarget.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
            }
        }
    }

    private void deleteRecursive(File source) throws IOException {
        if (source.isDirectory()) {
            File[] children = source.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        Files.delete(source.toPath());
    }

    private void validateSimpleName(String value, String label) {
        String name = value == null ? "" : value.trim();
        if (name.length() == 0) {
            throw new IllegalArgumentException(label + "不能为空。");
        }
        if (name.contains("/") || name.contains("\\") || name.contains(":")
                || name.contains("*") || name.contains("?") || name.contains("\"")
                || name.contains("<") || name.contains(">") || name.contains("|")) {
            throw new IllegalArgumentException(label + "不能包含路径分隔符或 Windows 非法字符。");
        }
        if (".".equals(name) || "..".equals(name)) {
            throw new IllegalArgumentException(label + "非法。");
        }
    }

    private DecodedFile decode(byte[] bytes) throws IOException {
        boolean utf8Bom = hasUtf8Bom(bytes);
        if (utf8Bom) {
            return new DecodedFile(new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8),
                    StandardCharsets.UTF_8, true);
        }

        try {
            return new DecodedFile(decodeStrict(bytes, StandardCharsets.UTF_8), StandardCharsets.UTF_8, false);
        } catch (CharacterCodingException ignored) {
            Charset gbk = Charset.forName("GBK");
            return new DecodedFile(new String(bytes, gbk), gbk, false);
        }
    }

    private byte[] encode(String content, String charsetName, boolean utf8Bom) throws IOException {
        Charset charset;
        try {
            charset = Charset.forName(charsetName);
        } catch (Exception e) {
            charset = StandardCharsets.UTF_8;
        }

        byte[] contentBytes = (content == null ? "" : content).getBytes(charset);
        if (utf8Bom && StandardCharsets.UTF_8.name().equalsIgnoreCase(charset.name())) {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            outputStream.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            outputStream.write(contentBytes);
            return outputStream.toByteArray();
        }
        return contentBytes;
    }

    private boolean hasUtf8Bom(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xEF
                && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF;
    }

    private String decodeStrict(byte[] bytes, Charset charset) throws CharacterCodingException {
        CharsetDecoder decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        CharBuffer charBuffer = decoder.decode(ByteBuffer.wrap(bytes));
        return charBuffer.toString();
    }

    private static class DecodedFile {
        private final String content;
        private final Charset charset;
        private final boolean utf8Bom;

        private DecodedFile(String content, Charset charset, boolean utf8Bom) {
            this.content = content;
            this.charset = charset;
            this.utf8Bom = utf8Bom;
        }
    }
}
