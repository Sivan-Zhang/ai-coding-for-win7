package com.company.aicoding.agent;

import com.company.aicoding.project.EditableFile;
import com.company.aicoding.project.FileContextReader;
import com.company.aicoding.project.FileNode;
import com.company.aicoding.project.ProjectFileTypes;
import com.company.aicoding.project.ProjectFileService;
import com.company.aicoding.project.ProjectPaths;
import com.company.aicoding.model.SelectedFile;
import com.company.aicoding.search.ProjectSearchService;
import com.company.aicoding.search.SearchResult;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ProjectAgentTools {
    private static final int DEFAULT_MAX_TOOL_OUTPUT_CHARS = 12000;

    private final ProjectFileService fileService = new ProjectFileService();
    private final ProjectSearchService searchService = new ProjectSearchService();
    private final long maxReadBytes;
    private final int maxToolOutputChars;

    public ProjectAgentTools(long maxReadBytes) {
        this(maxReadBytes, DEFAULT_MAX_TOOL_OUTPUT_CHARS);
    }

    public ProjectAgentTools(long maxReadBytes, int maxToolOutputChars) {
        this.maxReadBytes = maxReadBytes;
        this.maxToolOutputChars = Math.max(1000, maxToolOutputChars);
    }

    public String listProjectTree(File projectRoot, int maxDepth, int maxEntries) throws IOException {
        StringBuilder builder = new StringBuilder();
        File canonicalRoot = projectRoot.getCanonicalFile();
        list(canonicalRoot, canonicalRoot, 0, Math.max(1, maxDepth), Math.max(20, maxEntries), new int[]{0}, builder);
        return builder.toString();
    }

    public String projectSummary(File projectRoot) throws IOException {
        File canonicalRoot = projectRoot.getCanonicalFile();
        ProjectSummary summary = new ProjectSummary();
        collectProjectSummary(canonicalRoot, canonicalRoot, summary, 2000);

        StringBuilder builder = new StringBuilder();
        builder.append("=== PROJECT SUMMARY ===\n");
        builder.append("root: ").append(canonicalRoot.getName()).append('\n');
        builder.append("files: ").append(summary.fileCount).append('\n');
        builder.append("directories: ").append(summary.directoryCount).append('\n');
        builder.append("bytes: ").append(summary.totalBytes).append('\n');
        if (summary.truncated) {
            builder.append("scan: 文件过多，概要已截断。\n");
        }
        builder.append("\nextensions:\n");
        List<Map.Entry<String, Integer>> entries = new ArrayList<Map.Entry<String, Integer>>(summary.extensionCounts.entrySet());
        Collections.sort(entries, new Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> left, Map.Entry<String, Integer> right) {
                return Integer.compare(right.getValue(), left.getValue());
            }
        });
        int extensionLimit = Math.min(entries.size(), 12);
        for (int i = 0; i < extensionLimit; i++) {
            Map.Entry<String, Integer> entry = entries.get(i);
            builder.append("  ").append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
        }
        appendList(builder, "\nimportant files:\n", summary.importantFiles);
        for(String guide:new String[]{"AGENTS.md","CODEWISE.md"})if(new File(canonicalRoot,guide).isFile())builder.append("项目约定可按需读取：").append(guide).append('\n');
        appendList(builder, "\nsource roots:\n", summary.sourceRoots);
        return builder.toString();
    }

    public String readFiles(File projectRoot, List<String> paths) throws IOException {
        if (paths == null || paths.isEmpty()) {
            return "No file paths were provided.";
        }
        StringBuilder builder = new StringBuilder();
        File canonicalRoot = projectRoot.getCanonicalFile();
        int count = 0;
        for (String path : paths) {
            if (path == null || path.trim().length() == 0) {
                continue;
            }
            if (count++ >= 5) {
                builder.append("本次最多读取5个文件。PENDING_PATHS=").append(paths.subList(count - 1, paths.size()))
                        .append("，请单独调用 readFiles 继续读取，不代表这些文件不存在。\n");
                break;
            }
            String relativePath;
            File file;
            try {
                relativePath = ProjectPaths.normalizeSafeRelativeFilePath(canonicalRoot, path);
                file = resolveProjectFile(canonicalRoot, relativePath);
            } catch (IOException ex) {
                builder.append("SKIP ").append(path).append(": 非法路径（")
                        .append(ex.getMessage()).append(")\n");
                continue;
            }
            if (!file.isFile()) {
                builder.append("SKIP ").append(path).append(": 不是文件");
                if (!relativePath.equals(path.trim())) {
                    builder.append(" (normalized to ").append(relativePath).append(")");
                }
                builder.append('\n');
                continue;
            }
            try {
            if (ProjectFileTypes.isReadOnlyContextFile(file)) {
                if(ProjectFileTypes.isOfficeDocument(file)||ProjectFileTypes.isDocx(file)||ProjectFileTypes.isPdf(file)){
                    builder.append("=== DOCUMENT ").append(relativePath).append(" ===\n").append(readFileRange(canonicalRoot,relativePath,1,100));
                    continue;
                }
                List<SelectedFile> contextFiles = new FileContextReader(canonicalRoot, maxReadBytes, maxReadBytes)
                        .readSelectedFiles(Arrays.asList(new FileNode(file, relativePath, false)));
                builder.append("=== ATTACHMENT ").append(relativePath).append(" ===\n");
                if (!contextFiles.isEmpty()) {
                    String content = contextFiles.get(0).getContent();
                    int budget = maxToolOutputChars / Math.max(1, Math.min(5, paths.size()));
                    builder.append(content.substring(0, Math.min(content.length(), budget))).append("\n");
                    if (content.length() > budget) builder.append("[附件仅显示摘要；完整内容尚未读取，可单独读取该附件。]\n");
                }
            } else {
                builder.append("=== FILE ").append(relativePath).append(" ===\n");
                builder.append(com.company.aicoding.project.TextRangeReader.read(file, relativePath, 1, 120,
                        maxToolOutputChars / Math.max(1, Math.min(5, paths.size()))));
            }
            } catch (IOException ex) {
                builder.append("READ_FAILED ").append(relativePath).append(": ").append(ex.getMessage()).append('\n');
            }
        }
        return builder.toString();
    }

    public String fileOutline(File projectRoot, List<String> paths) throws IOException {
        if (paths == null || paths.isEmpty()) {
            return "No file paths were provided.";
        }
        StringBuilder builder = new StringBuilder();
        File canonicalRoot = projectRoot.getCanonicalFile();
        int count = 0;
        for (String path : paths) {
            if (path == null || path.trim().length() == 0) {
                continue;
            }
            if (count++ >= 5) {
                builder.append("最多一次分析 5 个文件，其余已跳过。\n");
                break;
            }
            File file;
            try {
                String relativePath = ProjectPaths.normalizeSafeRelativeFilePath(canonicalRoot, path);
                file = resolveProjectFile(canonicalRoot, relativePath);
            } catch (IOException ex) {
                builder.append("SKIP ").append(path).append(": 非法路径（")
                        .append(ex.getMessage()).append(")\n");
                continue;
            }
            if (!file.isFile()) {
                builder.append("SKIP ").append(path).append(": 不是文件\n");
                continue;
            }
            EditableFile editableFile = fileService.readEditableFile(canonicalRoot, file, maxReadBytes);
            builder.append("=== OUTLINE ").append(editableFile.getRelativePath()).append(" ===\n");
            appendOutline(builder, editableFile.getContent());
            if (builder.length() > maxToolOutputChars) {
                builder.setLength(maxToolOutputChars);
                builder.append("\n... 工具结果过长，已截断。请使用 readFileRange 读取具体行范围。\n");
                break;
            }
        }
        return builder.toString();
    }

    public String readSymbol(File projectRoot, List<String> paths, String query) throws IOException {
        if (paths == null || paths.isEmpty()) {
            return "No file paths were provided.";
        }
        if (query == null || query.trim().length() == 0) {
            return "No symbol query was provided.";
        }
        String symbol = query.trim();
        String symbolLower = symbol.toLowerCase(Locale.ENGLISH);
        StringBuilder builder = new StringBuilder();
        File canonicalRoot = projectRoot.getCanonicalFile();
        int pathCount = 0;
        int matches = 0;
        for (String path : paths) {
            if (path == null || path.trim().length() == 0) {
                continue;
            }
            if (pathCount++ >= 5) {
                builder.append("Only the first 5 files were inspected.\n");
                break;
            }
            File file;
            try {
                String relativePath = ProjectPaths.normalizeSafeRelativeFilePath(canonicalRoot, path);
                file = resolveProjectFile(canonicalRoot, relativePath);
            } catch (IOException ex) {
                builder.append("SKIP ").append(path).append(": 非法路径（")
                        .append(ex.getMessage()).append(")\n");
                continue;
            }
            if (!file.isFile()) {
                builder.append("SKIP ").append(path).append(": not a file\n");
                continue;
            }
            List<String> lines = readLines(file);
            String displayPath = canonicalRoot.toURI().relativize(file.toURI()).getPath();
            for (int i = 0; i < lines.size() && matches < 8; i++) {
                String outline = outlineLine(lines.get(i));
                if (outline.length() == 0
                        || !outline.toLowerCase(Locale.ENGLISH).contains(symbolLower)) {
                    continue;
                }
                int start = i + 1;
                int end = findSymbolEndLine(lines, i);
                builder.append("=== SYMBOL ").append(displayPath).append(" lines ")
                        .append(start).append("-").append(end).append(" ===\n");
                appendNumberedLines(builder, lines, start, end);
                matches++;
                if (builder.length() > maxToolOutputChars) {
                    builder.setLength(maxToolOutputChars);
                    builder.append("\n... tool result truncated. Use readFileRange for a smaller range.\n");
                    return builder.toString();
                }
            }
        }
        if (matches == 0) {
            return "No symbol matched: " + symbol;
        }
        return builder.toString();
    }

    public String searchText(File projectRoot, String query) throws IOException {
        if (query == null || query.trim().length() == 0) {
            return "No search query was provided.";
        }
        List<SearchResult> results = searchService.search(projectRoot, Arrays.asList(query.trim()), 12);
        if (results.isEmpty()) {
            return "未找到匹配文件。";
        }
        StringBuilder builder = new StringBuilder();
        for (SearchResult result : results) {
            builder.append(result.getRelativePath()).append(" score=").append(result.getScore()).append('\n');
            for (String snippet : searchSnippets(result.getFile(), query.trim(), 3)) {
                builder.append("  ").append(snippet).append('\n');
            }
        }
        return builder.toString();
    }

    public String readAroundText(File projectRoot, List<String> paths, String query, Integer contextLines) throws IOException {
        if (query == null || query.trim().length() == 0) {
            return "No search query was provided.";
        }
        File canonicalRoot = projectRoot.getCanonicalFile();
        List<File> files = candidateFilesForText(canonicalRoot, paths, query.trim());
        if (files.isEmpty()) {
            return "未找到可读取的候选文件。";
        }

        int context = contextLines == null ? 3 : Math.max(0, Math.min(20, contextLines.intValue()));
        String queryLower = query.trim().toLowerCase(Locale.ENGLISH);
        StringBuilder builder = new StringBuilder();
        int totalMatches = 0;
        for (File file : files) {
            List<String> lines = readLines(file);
            int fileMatches = 0;
            for (int i = 0; i < lines.size() && fileMatches < 3 && totalMatches < 12; i++) {
                if (lines.get(i).toLowerCase(Locale.ENGLISH).contains(queryLower)) {
                    String relativePath = canonicalRoot.toURI().relativize(file.getCanonicalFile().toURI()).getPath();
                    int start = Math.max(1, i + 1 - context);
                    int end = Math.min(lines.size(), i + 1 + context);
                    builder.append("=== MATCH ").append(relativePath).append(" lines ")
                            .append(start).append("-").append(end).append(" ===\n");
                    appendNumberedLines(builder, lines, start, end);
                    fileMatches++;
                    totalMatches++;
                    if (builder.length() > maxToolOutputChars) {
                        builder.setLength(maxToolOutputChars);
                        builder.append("\n... 工具结果过长，已截断。请缩小 readAroundText 范围或改用 readFileRange。\n");
                        return builder.toString();
                    }
                }
            }
        }
        if (totalMatches == 0) {
            return "候选文件中未找到匹配文本：" + query.trim();
        }
        return builder.toString();
    }

    public String findFiles(File projectRoot, String pattern) throws IOException {
        if (pattern == null || pattern.trim().length() == 0) {
            return "No file pattern was provided.";
        }
        File canonicalRoot = projectRoot.getCanonicalFile();
        String normalizedPattern = ProjectPaths.normalizeRelativePath(canonicalRoot, pattern);
        if (!normalizedPattern.contains("*") && !normalizedPattern.contains("?")) {
            File exact = resolveProjectFile(canonicalRoot, ProjectPaths.normalizeSafeRelativeFilePath(canonicalRoot, pattern));
            if (exact.isFile()) return canonicalRoot.toURI().relativize(exact.toURI()).getPath() + "\n";
        }
        if (!normalizedPattern.contains("/")) normalizedPattern = "**/" + normalizedPattern;
        Pattern regex = Pattern.compile(globToRegex(normalizedPattern), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        List<String> matches = new ArrayList<String>();
        collectMatchingFiles(canonicalRoot, canonicalRoot, regex, matches, 80);
        if (matches.isEmpty()) {
            return "未找到匹配文件：" + normalizedPattern;
        }
        StringBuilder builder = new StringBuilder();
        for (String match : matches) {
            builder.append(match).append('\n');
        }
        if (matches.size() >= 80) {
            builder.append("... 匹配文件过多，已截断。\n");
        }
        return builder.toString();
    }

    public String readFileRange(File projectRoot, String path, Integer startLine, Integer endLine) throws IOException {
        if (path == null || path.trim().length() == 0) {
            return "No file path was provided.";
        }
        File canonicalRoot = projectRoot.getCanonicalFile();
        File file;
        try {
            String relativePath = ProjectPaths.normalizeSafeRelativeFilePath(canonicalRoot, path);
            file = resolveProjectFile(canonicalRoot, relativePath);
        } catch (IOException ex) {
            return "SKIP " + path + ": 非法路径（" + ex.getMessage() + "）";
        }
        if (!file.isFile()) {
            return "SKIP " + path + ": 不是文件";
        }
        int start = startLine == null ? 1 : Math.max(1, startLine.intValue());
        int end = endLine == null ? start + 120 : Math.max(start, endLine.intValue());
        end = Math.min(end, start + 240);
        if(ProjectFileTypes.isOfficeDocument(file)||ProjectFileTypes.isDocx(file)||ProjectFileTypes.isPdf(file)){
            java.nio.file.Path directory=canonicalRoot.toPath().resolve(".codewise-document-cache");
            if(java.nio.file.Files.isSymbolicLink(directory)||!directory.toFile().getCanonicalFile().toPath().startsWith(canonicalRoot.toPath()))throw new IOException("文档缓存路径异常。");
            java.nio.file.Files.createDirectories(directory);
            String key=file.getCanonicalPath()+":"+file.lastModified()+":"+file.length();StringBuilder name=new StringBuilder();
            try{for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)))name.append(String.format("%02x",b));}catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}
            java.nio.file.Path cache=directory.resolve(name+".txt");if(java.nio.file.Files.isSymbolicLink(cache))throw new IOException("文档缓存文件异常。");
            if(!java.nio.file.Files.isRegularFile(cache))java.nio.file.Files.write(cache,(ProjectFileTypes.isPdf(file)?com.company.aicoding.project.PdfSupport.extractText(file,2000000):com.company.aicoding.project.OfficeDocumentSupport.extractText(file,2000000)).getBytes(StandardCharsets.UTF_8));
            return "文档提取文本（行号不是原文页码；最多提取200万字符，超出部分需另行分拆）："+path+"\n"+
                    com.company.aicoding.project.TextRangeReader.read(cache.toFile(),path,start,end,maxToolOutputChars);
        }
        return com.company.aicoding.project.TextRangeReader.read(file,
                canonicalRoot.toURI().relativize(file.toURI()).getPath(), start, end, maxToolOutputChars);
    }

    private File resolveProjectFile(File canonicalRoot, String relativePath) throws IOException {
        File file = new File(canonicalRoot, relativePath).getCanonicalFile();
        FileContextReader.ensureInsideRoot(canonicalRoot, file);
        return file;
    }

    private void list(File root, File file, int depth, int maxDepth, int maxEntries, int[] count,
                      StringBuilder builder) throws IOException {
        if (count[0] >= maxEntries) {
            return;
        }
        String name = root.equals(file) ? "." : root.toURI().relativize(file.toURI()).getPath();
        for (int i = 0; i < depth; i++) {
            builder.append("  ");
        }
        builder.append(file.isDirectory() ? "[D] " : "[F] ").append(name).append('\n');
        count[0]++;
        if (!file.isDirectory() || depth >= maxDepth) {
            return;
        }
        File[] children = file.listFiles();
        if (children == null) {
            return;
        }
        Arrays.sort(children);
        for (File child : children) {
            String childName = child.getName();
            if (isIgnoredDirectory(childName)) {
                continue;
            }
            list(root, child, depth + 1, maxDepth, maxEntries, count, builder);
            if (count[0] >= maxEntries) {
                builder.append("... 列表过长，已截断。\n");
                break;
            }
        }
    }

    private void collectMatchingFiles(File root, File directory, Pattern pattern, List<String> matches, int limit)
            throws IOException {
        if (matches.size() >= limit) {
            return;
        }
        File[] children = directory.listFiles();
        if (children == null) {
            return;
        }
        Arrays.sort(children);
        for (File child : children) {
            String childName = child.getName();
            if (child.isDirectory()) {
                if (java.nio.file.Files.isSymbolicLink(child.toPath()) || !child.getAbsoluteFile().equals(child.getCanonicalFile())) continue;
                if (isIgnoredDirectory(childName)) {
                    continue;
                }
                collectMatchingFiles(root, child, pattern, matches, limit);
            } else {
                String relativePath = root.toURI().relativize(child.getCanonicalFile().toURI()).getPath();
                if (pattern.matcher(relativePath).matches()) {
                    matches.add(relativePath);
                    if (matches.size() >= limit) {
                        return;
                    }
                }
            }
        }
    }

    private void collectProjectSummary(File root, File directory, ProjectSummary summary, int limit) throws IOException {
        if (summary.fileCount >= limit) {
            summary.truncated = true;
            return;
        }
        File[] children = directory.listFiles();
        if (children == null) {
            return;
        }
        Arrays.sort(children);
        for (File child : children) {
            String childName = child.getName();
            if (child.isDirectory()) {
                if (isIgnoredDirectory(childName)) {
                    continue;
                }
                summary.directoryCount++;
                String relativeDir = root.toURI().relativize(child.getCanonicalFile().toURI()).getPath();
                if (looksLikeSourceRoot(relativeDir) && summary.sourceRoots.size() < 40) {
                    summary.sourceRoots.add(relativeDir);
                }
                collectProjectSummary(root, child, summary, limit);
                if (summary.truncated) {
                    return;
                }
            } else {
                String relativePath = root.toURI().relativize(child.getCanonicalFile().toURI()).getPath();
                summary.fileCount++;
                summary.totalBytes += Math.max(0L, child.length());
                String extension = extensionOf(childName);
                Integer count = summary.extensionCounts.get(extension);
                summary.extensionCounts.put(extension, count == null ? 1 : count + 1);
                if ((isImportantFile(childName) || looksLikeEntryFile(relativePath)) && summary.importantFiles.size() < 60) {
                    summary.importantFiles.add(relativePath);
                }
                if (summary.fileCount >= limit) {
                    summary.truncated = true;
                    return;
                }
            }
        }
    }

    private boolean isIgnoredDirectory(String name) {
        return ".svn".equals(name) || ".git".equals(name) || ".idea".equals(name) || ".codewise-drafts".equals(name) || name.startsWith(".codewise-operations") || name.startsWith(".codewise-tool-cache") || name.startsWith(".codewise-web-cache") || name.startsWith(".codewise-command-logs") || name.startsWith(".codewise-document-cache") || name.startsWith(".codewise-office-")
                || "target".equals(name) || "node_modules".equals(name)
                || "dist".equals(name) || "logs".equals(name);
    }

    private boolean isImportantFile(String name) {
        String lower = name.toLowerCase();
        return "pom.xml".equals(lower) || "build.gradle".equals(lower) || "settings.gradle".equals(lower)
                || "package.json".equals(lower) || "README.md".equals(name) || "readme.md".equals(lower)
                || "requirements.txt".equals(lower) || "setup.py".equals(lower) || "dockerfile".equals(lower)
                || "application.yml".equals(lower) || "application.yaml".equals(lower)
                || "application.properties".equals(lower);
    }

    private boolean looksLikeEntryFile(String relativePath) {
        String lower = relativePath.toLowerCase();
        return lower.endsWith("application.java") || lower.endsWith("/main.java")
                || lower.endsWith("/app.py") || lower.endsWith("/main.py")
                || lower.endsWith("/index.html") || lower.endsWith("/index.js")
                || lower.endsWith("/index.ts") || lower.endsWith("/app.vue");
    }

    private boolean looksLikeSourceRoot(String relativeDir) {
        return "src/".equals(relativeDir) || "src/main/".equals(relativeDir)
                || "src/main/java/".equals(relativeDir) || "src/test/".equals(relativeDir)
                || "src/test/java/".equals(relativeDir) || "app/".equals(relativeDir)
                || "pages/".equals(relativeDir) || "components/".equals(relativeDir)
                || "public/".equals(relativeDir);
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "[no extension]";
        }
        return name.substring(dot).toLowerCase();
    }

    private void appendList(StringBuilder builder, String title, List<String> values) {
        builder.append(title);
        if (values.isEmpty()) {
            builder.append("  [none]\n");
            return;
        }
        for (String value : values) {
            builder.append("  ").append(value).append('\n');
        }
    }

    private List<File> candidateFilesForText(File canonicalRoot, List<String> paths, String query) throws IOException {
        List<File> files = new ArrayList<File>();
        if (paths != null && !paths.isEmpty()) {
            for (String path : paths) {
                if (path == null || path.trim().length() == 0 || files.size() >= 5) {
                    continue;
                }
                File file;
                try {
                    String relativePath = ProjectPaths.normalizeSafeRelativeFilePath(canonicalRoot, path);
                    file = resolveProjectFile(canonicalRoot, relativePath);
                } catch (IOException ignored) {
                    continue;
                }
                if (file.isFile()) {
                    files.add(file);
                }
            }
            return files;
        }
        List<SearchResult> results = searchService.search(canonicalRoot, Arrays.asList(query), 5);
        for (SearchResult result : results) {
            files.add(result.getFile());
        }
        return files;
    }

    private List<String> readLines(File file) {
        try {
            return java.nio.file.Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (Exception utf8Error) {
            try {
                return java.nio.file.Files.readAllLines(file.toPath(), Charset.forName("GBK"));
            } catch (Exception ignored) {
                return new ArrayList<String>();
            }
        }
    }

    private void appendNumberedLines(StringBuilder builder, List<String> lines, int start, int end) {
        for (int lineNumber = start; lineNumber <= end && lineNumber <= lines.size(); lineNumber++) {
            builder.append(lineNumber).append(": ").append(lines.get(lineNumber - 1)).append('\n');
        }
    }

    private void appendOutline(StringBuilder builder, String content) {
        String[] lines = content == null ? new String[0] : content.split("\\r?\\n", -1);
        int matches = 0;
        for (int i = 0; i < lines.length && matches < 120; i++) {
            String outline = outlineLine(lines[i]);
            if (outline.length() > 0) {
                builder.append(i + 1).append(": ").append(outline).append('\n');
                matches++;
            }
        }
        if (matches == 0) {
            builder.append("[no obvious declarations found]\n");
        }
    }

    private int findSymbolEndLine(List<String> lines, int startIndex) {
        int maxEndIndex = Math.min(lines.size() - 1, startIndex + 160);
        int braceDepth = 0;
        boolean sawOpenBrace = false;
        for (int i = startIndex; i <= maxEndIndex; i++) {
            String line = lines.get(i);
            for (int j = 0; j < line.length(); j++) {
                char ch = line.charAt(j);
                if (ch == '{') {
                    braceDepth++;
                    sawOpenBrace = true;
                } else if (ch == '}') {
                    braceDepth--;
                    if (sawOpenBrace && braceDepth <= 0) {
                        return i + 1;
                    }
                }
            }
        }
        if (sawOpenBrace) {
            return maxEndIndex + 1;
        }
        int nextOutline = findNextOutlineLine(lines, startIndex + 1, Math.min(lines.size() - 1, startIndex + 80));
        if (nextOutline > startIndex) {
            return nextOutline;
        }
        return Math.min(lines.size(), startIndex + 60);
    }

    private int findNextOutlineLine(List<String> lines, int startIndex, int maxEndIndex) {
        for (int i = startIndex; i <= maxEndIndex; i++) {
            if (outlineLine(lines.get(i)).length() > 0) {
                return i;
            }
        }
        return -1;
    }

    private String outlineLine(String line) {
        String trimmed = line == null ? "" : line.trim();
        if (trimmed.length() == 0 || trimmed.startsWith("//") || trimmed.startsWith("*")
                || trimmed.startsWith("/*") || trimmed.startsWith("# ")) {
            return "";
        }
        if (matches(trimmed, "^(public|private|protected|abstract|final|static|\\s)*\\s*(class|interface|enum)\\s+\\w+.*")) {
            return compactLine(trimmed);
        }
        if (matches(trimmed, "^(public|private|protected|static|final|synchronized|abstract|native|\\s)+[\\w<>\\[\\], ?]+\\s+\\w+\\s*\\([^;]*\\)\\s*(\\{|throws\\s+.*|$)")) {
            return compactLine(trimmed);
        }
        if (matches(trimmed, "^(def|class)\\s+\\w+.*")) {
            return compactLine(trimmed);
        }
        if (matches(trimmed, "^(export\\s+)?(async\\s+)?function\\s+\\w+\\s*\\(.*")) {
            return compactLine(trimmed);
        }
        if (matches(trimmed, "^(export\\s+)?(class|interface|type)\\s+\\w+.*")) {
            return compactLine(trimmed);
        }
        if (matches(trimmed, "^(const|let|var)\\s+\\w+\\s*=\\s*(async\\s*)?\\(?.*=>.*")) {
            return compactLine(trimmed);
        }
        if (matches(trimmed, "^<\\s*(template|script|style|mapper|select|insert|update|delete|bean|dependency|plugin|route)\\b.*")) {
            return compactLine(trimmed);
        }
        return "";
    }

    private boolean matches(String value, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(value);
        return matcher.find();
    }

    private List<String> searchSnippets(File file, String query, int limit) {
        List<String> snippets = new ArrayList<String>();
        if (file == null || query == null || query.length() == 0 || file.length() > 300000L) {
            return snippets;
        }
        String queryLower = query.toLowerCase(Locale.ENGLISH);
        List<String> lines;
        try {
            lines = java.nio.file.Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (Exception utf8Error) {
            try {
                lines = java.nio.file.Files.readAllLines(file.toPath(), Charset.forName("GBK"));
            } catch (Exception ignored) {
                return snippets;
            }
        }
        for (int i = 0; i < lines.size() && snippets.size() < limit; i++) {
            String line = lines.get(i);
            if (line.toLowerCase(Locale.ENGLISH).contains(queryLower)) {
                snippets.add("line " + (i + 1) + ": " + compactLine(line));
            }
        }
        return snippets;
    }

    private String compactLine(String line) {
        String value = line == null ? "" : line.trim().replace('\t', ' ');
        while (value.contains("  ")) {
            value = value.replace("  ", " ");
        }
        if (value.length() > 180) {
            return value.substring(0, 180) + "...";
        }
        return value;
    }

    private String globToRegex(String pattern) {
        StringBuilder regex = new StringBuilder();
        for (int i = 0; i < pattern.length(); i++) {
            char ch = pattern.charAt(i);
            if (ch == '*') {
                boolean doublestar = i + 1 < pattern.length() && pattern.charAt(i + 1) == '*';
                if (doublestar) {
                    boolean followedBySlash = i + 2 < pattern.length() && pattern.charAt(i + 2) == '/';
                    if (followedBySlash) {
                        regex.append("(?:.*/)?");
                        i += 2;
                    } else {
                        regex.append(".*");
                        i++;
                    }
                } else {
                    regex.append("[^/]*");
                }
            } else if (ch == '?') {
                regex.append("[^/]");
            } else if (".()[]{}+$^|\\".indexOf(ch) >= 0) {
                regex.append('\\').append(ch);
            } else {
                regex.append(ch);
            }
        }
        return regex.toString();
    }

    private static class ProjectSummary {
        private int fileCount;
        private int directoryCount;
        private long totalBytes;
        private boolean truncated;
        private final Map<String, Integer> extensionCounts = new LinkedHashMap<String, Integer>();
        private final List<String> importantFiles = new ArrayList<String>();
        private final List<String> sourceRoots = new ArrayList<String>();
    }
}
