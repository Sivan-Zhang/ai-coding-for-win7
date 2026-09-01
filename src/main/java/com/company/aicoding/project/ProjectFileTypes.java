package com.company.aicoding.project;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class ProjectFileTypes {
    private static final Set<String> EDITABLE_TEXT_EXTENSIONS = new HashSet<String>(Arrays.asList(
            ".java", ".xml", ".vue", ".js", ".ts", ".sql", ".properties", ".yml", ".yaml",
            ".jsp", ".html", ".css", ".scss", ".md", ".txt", ".json", ".py", ".bat", ".cmd",
            ".sh", ".kt", ".groovy", ".gradle", ".ini", ".conf", ".csv", ".log"
    ));

    private static final Set<String> DOCUMENT_CONTEXT_EXTENSIONS = new HashSet<String>(Arrays.asList(
            ".doc", ".docx", ".pdf", ".xls", ".xlsx", ".ppt", ".pptx"
    ));

    private static final Set<String> OFFICE_DOCUMENT_CONTEXT_EXTENSIONS = new HashSet<String>(Arrays.asList(
            ".doc", ".xls", ".xlsx", ".ppt", ".pptx"
    ));

    private static final Set<String> IMAGE_CONTEXT_EXTENSIONS = new HashSet<String>(Arrays.asList(
            ".png", ".jpg", ".jpeg", ".gif", ".bmp", ".webp"
    ));

    private ProjectFileTypes() {
    }

    public static boolean isEditableTextFile(File file) {
        return file != null && file.isFile() && EDITABLE_TEXT_EXTENSIONS.contains(extension(file.getName()));
    }

    public static boolean isSupportedContextFile(File file) {
        if (file == null || !file.isFile()) {
            return false;
        }
        String extension = extension(file.getName());
        return EDITABLE_TEXT_EXTENSIONS.contains(extension)
                || DOCUMENT_CONTEXT_EXTENSIONS.contains(extension)
                || IMAGE_CONTEXT_EXTENSIONS.contains(extension);
    }

    public static boolean isReadOnlyContextFile(File file) {
        if (file == null || !file.isFile()) {
            return false;
        }
        return !isEditableTextFile(file) && isSupportedContextFile(file);
    }

    public static boolean isDocx(File file) {
        return hasExtension(file, ".docx");
    }

    public static boolean isWordDocument(File file) {
        return hasExtension(file, ".doc") || hasExtension(file, ".docx");
    }

    public static boolean isOfficeDocument(File file) {
        return file != null && OFFICE_DOCUMENT_CONTEXT_EXTENSIONS.contains(extension(file.getName()));
    }

    public static boolean isImage(File file) {
        return file != null && IMAGE_CONTEXT_EXTENSIONS.contains(extension(file.getName()));
    }

    public static boolean isPdf(File file) {
        return hasExtension(file, ".pdf");
    }

    private static boolean hasExtension(File file, String expectedExtension) {
        return file != null && expectedExtension.equals(extension(file.getName()));
    }

    private static String extension(String name) {
        String value = name == null ? "" : name.toLowerCase(Locale.ENGLISH);
        int dot = value.lastIndexOf('.');
        return dot < 0 ? "" : value.substring(dot);
    }
}
