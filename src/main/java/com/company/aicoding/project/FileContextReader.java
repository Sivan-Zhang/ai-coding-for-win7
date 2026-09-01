package com.company.aicoding.project;

import com.company.aicoding.model.SelectedFile;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.awt.image.BufferedImage;
import java.nio.charset.Charset;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipFile;
import java.util.zip.ZipEntry;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

public class FileContextReader {
    private final File projectRoot;
    private final long maxFileBytes;
    private final long maxTotalBytes;
    private final OcrEngine ocrEngine;

    public FileContextReader(File projectRoot, long maxFileBytes, long maxTotalBytes) {
        this(projectRoot, maxFileBytes, maxTotalBytes, TesseractOcrEngine.createDefault());
    }

    public FileContextReader(File projectRoot, long maxFileBytes, long maxTotalBytes, OcrEngine ocrEngine) {
        this.projectRoot = projectRoot;
        this.maxFileBytes = maxFileBytes;
        this.maxTotalBytes = maxTotalBytes;
        this.ocrEngine = ocrEngine;
    }

    public List<SelectedFile> readSelectedFiles(List<FileNode> selectedNodes) throws IOException {
        List<SelectedFile> selectedFiles = new ArrayList<SelectedFile>();
        long totalBytes = 0L;
        File canonicalRoot = projectRoot.getCanonicalFile();

        for (FileNode node : selectedNodes) {
            File file = node.getFile().getCanonicalFile();
            ensureInsideRoot(canonicalRoot, file);
            if (!file.isFile()) {
                continue;
            }
            if (ProjectFileTypes.isReadOnlyContextFile(file)) {
                String context = readContextOnlyFile(file);
                long contextBytes = context.getBytes(StandardCharsets.UTF_8).length;
                if (contextBytes > maxFileBytes) {
                    throw new IOException("附件提取后的上下文过大，已跳过处理：" + node.getRelativePath());
                }
                totalBytes += contextBytes;
                if (totalBytes > maxTotalBytes) {
                    throw new IOException("所选文件总上下文超过限制，请减少选择文件数量。");
                }
                selectedFiles.add(new SelectedFile(file, node.getRelativePath(), context,
                        "UTF-8", false, false, true));
            } else {
                long fileBytes = file.length();
                if (fileBytes > maxFileBytes) {
                    throw new IOException("文件过大，已跳过处理：" + node.getRelativePath());
                }
                totalBytes += fileBytes;
                if (totalBytes > maxTotalBytes) {
                    throw new IOException("所选文件总大小超过限制，请减少选择文件数量。");
                }
                byte[] bytes = Files.readAllBytes(file.toPath());
                DecodedFile decodedFile = decode(bytes);
                selectedFiles.add(new SelectedFile(file, node.getRelativePath(), decodedFile.content,
                        decodedFile.charset.name(), decodedFile.utf8Bom));
            }
        }

        return selectedFiles;
    }

    private String readContextOnlyFile(File file) throws IOException {
        if (ProjectFileTypes.isDocx(file)) {
            return readDocxText(file);
        }
        if (ProjectFileTypes.isOfficeDocument(file)) {
            return OfficeDocumentSupport.extractText(file, 60000);
        }
        if (ProjectFileTypes.isImage(file)) {
            return describeImage(file);
        }
        if (ProjectFileTypes.isPdf(file)) {
            return PdfSupport.extractText(file, 60000);
        }
        return "[Read-only attachment: " + file.getName() + ", " + file.length() + " bytes.]";
    }

    private String readDocxText(File file) throws IOException {
        ZipFile zipFile = new ZipFile(file);
        try {
            ZipEntry entry = zipFile.getEntry("word/document.xml");
            if (entry == null) {
                return "[DOCX attachment: " + file.getName() + ", text could not be extracted.]";
            }
            byte[] bytes = readAll(zipFile.getInputStream(entry));
            String xml = new String(bytes, StandardCharsets.UTF_8);
            String text = xml.replaceAll("<w:tab\\s*/>", "\t")
                    .replaceAll("</w:p>", "\n")
                    .replaceAll("<[^>]+>", "")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace("&amp;", "&")
                    .replace("&quot;", "\"")
                    .replace("&apos;", "'");
            return text.trim().length() == 0 ? "[DOCX attachment: no text extracted.]" : text.trim();
        } finally {
            zipFile.close();
        }
    }

    private byte[] readAll(java.io.InputStream inputStream) throws IOException {
        try {
            java.io.ByteArrayOutputStream outputStream = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int length;
            while ((length = inputStream.read(buffer)) >= 0) {
                outputStream.write(buffer, 0, length);
            }
            return outputStream.toByteArray();
        } finally {
            inputStream.close();
        }
    }

    private String describeImage(File file) throws IOException {
        BufferedImage image = ImageIO.read(file);
        StringBuilder description = new StringBuilder();
        if (image == null) {
            description.append("[Image attachment: ").append(file.getName()).append(", ")
                    .append(file.length()).append(" bytes. Image dimensions could not be read.]");
        } else {
            description.append("[Image attachment: ").append(file.getName()).append(", ")
                    .append(image.getWidth()).append('x').append(image.getHeight()).append(", ")
                    .append(file.length()).append(" bytes.]");
        }

        if (ocrEngine == null) {
            return description.append("\n[Local OCR unavailable.]").toString();
        }
        try {
            OcrResult result = ocrEngine.recognize(file);
            if (result.isSuccessful()) {
                description.append("\n[Local OCR: engine=").append(result.getEngine())
                        .append(", language=").append(result.getLanguage()).append("]\n");
                description.append(result.getText().length() == 0
                        ? "[No text was recognized in the image.]" : result.getText());
            } else if (result.isAvailable()) {
                description.append("\n[Local OCR failed: ").append(result.getMessage()).append(']');
            } else {
                description.append("\n[Local OCR unavailable: ").append(result.getMessage()).append(']');
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            description.append("\n[Local OCR was interrupted.]");
        } catch (IOException ex) {
            description.append("\n[Local OCR failed: ").append(ex.getMessage()).append(']');
        }
        return description.toString();
    }

    public static void ensureInsideRoot(File canonicalRoot, File canonicalFile) throws IOException {
        String rootPath = canonicalRoot.getPath();
        String filePath = canonicalFile.getPath();
        if (!filePath.equals(rootPath) && !filePath.startsWith(rootPath + File.separator)) {
            throw new IOException("禁止访问项目目录外文件：" + filePath);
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
