package com.company.aicoding.project;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class ProjectScanner {
    private static final String TEMP_ATTACHMENT_DIR_NAME = "临时附件";

    private static final Set<String> IGNORED_DIRS = new HashSet<String>(Arrays.asList(
            ".svn", ".git", ".idea", ".codewise-drafts", ".codewise-operations", ".codewise-tool-cache", ".codewise-web-cache", ".codewise-command-logs", ".codewise-document-cache", ".codewise-office-preview", ".codewise-office-backups", "target", "node_modules", "dist", "logs", "build", "out"
    ));

    private static final Set<String> IGNORED_EXTENSIONS = new HashSet<String>(Arrays.asList(
            ".class", ".jar", ".war", ".ear", ".zip", ".rar", ".7z", ".exe", ".dll", ".so", ".dylib",
            ".ico"
    ));

    public static final Set<String> CODE_EXTENSIONS = new HashSet<String>(Arrays.asList(
            ".java", ".xml", ".vue", ".js", ".ts", ".sql", ".properties", ".yml", ".yaml",
            ".jsp", ".html", ".css", ".scss", ".md", ".txt", ".json", ".py", ".bat", ".cmd",
            ".sh", ".kt", ".groovy", ".gradle"
    ));

    public FileNode scan(File projectRoot) throws IOException {
        File canonicalRoot = projectRoot.getCanonicalFile();
        return scanNode(canonicalRoot, canonicalRoot, "");
    }

    private FileNode scanNode(File root, File file, String relativePath) throws IOException {
        FileNode node = new FileNode(file, normalize(relativePath), file.isDirectory());
        if (!file.isDirectory()) {
            return node;
        }

        File[] files = file.listFiles();
        if (files == null) {
            return node;
        }

        java.util.List<File> children = Arrays.asList(files);
        Collections.sort(children, new Comparator<File>() {
            @Override
            public int compare(File left, File right) {
                if (isTempAttachmentDirectory(left) != isTempAttachmentDirectory(right)) {
                    return isTempAttachmentDirectory(left) ? -1 : 1;
                }
                if (left.isDirectory() != right.isDirectory()) {
                    return left.isDirectory() ? -1 : 1;
                }
                return left.getName().compareToIgnoreCase(right.getName());
            }
        });

        for (File child : children) {
            if (shouldIgnore(child)) {
                continue;
            }
            String childRelativePath = root.toURI().relativize(child.getCanonicalFile().toURI()).getPath();
            node.addChild(scanNode(root, child, childRelativePath));
        }
        return node;
    }

    public boolean isSupportedCodeFile(File file) {
        return ProjectFileTypes.isEditableTextFile(file);
    }

    private boolean shouldIgnore(File file) {
        String name = file.getName().toLowerCase(Locale.ENGLISH);
        if (file.isDirectory() && IGNORED_DIRS.contains(name)) {
            return true;
        }
        return false;
    }

    private boolean isTempAttachmentDirectory(File file) {
        return file != null && file.isDirectory() && TEMP_ATTACHMENT_DIR_NAME.equals(file.getName());
    }

    private boolean hasExtension(String name, Set<String> extensions) {
        for (String extension : extensions) {
            if (name.endsWith(extension)) {
                return true;
            }
        }
        return false;
    }

    private String normalize(String value) {
        return value == null ? "" : value.replace('\\', '/');
    }
}
