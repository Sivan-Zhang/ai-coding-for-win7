package com.company.aicoding.project;

import java.io.File;
import java.io.IOException;

public final class ProjectPaths {
    private ProjectPaths() {
    }

    public static String normalizeRelativePath(File projectRoot, String path) {
        if (path == null) {
            return "";
        }
        String normalized = path.trim();
        while(normalized.length()>1&&((normalized.startsWith("`")&&normalized.endsWith("`"))
                ||(normalized.startsWith("\"")&&normalized.endsWith("\""))
                ||(normalized.startsWith("'")&&normalized.endsWith("'"))))
            normalized=normalized.substring(1,normalized.length()-1).trim();
        normalized=normalized.replace('\\', '/');
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }
        if (projectRoot != null) {
            String rootName = projectRoot.getName();
            if (rootName != null && rootName.length() > 0 && normalized.startsWith(rootName + "/")) {
                normalized = normalized.substring(rootName.length() + 1);
            }
        }
        return normalized;
    }

    public static String normalizeSafeRelativeFilePath(File projectRoot, String path) throws IOException {
        String normalized = normalizeRelativePath(projectRoot, path);
        if (normalized.length() == 0) {
            throw new IOException("路径不能为空。");
        }
        if (normalized.matches("(?s).*[\\x00-\\x1f\\x7f].*")) {
            throw new IOException("路径包含不可用的控制字符。");
        }
        if (normalized.startsWith("/") || normalized.startsWith("\\")
                || normalized.matches("^[A-Za-z]:.*")) {
            throw new IOException("只允许项目内相对路径：" + abbreviate(normalized));
        }
        if (normalized.indexOf(':') >= 0 || normalized.indexOf('*') >= 0 || normalized.indexOf('?') >= 0
                || normalized.indexOf('"') >= 0 || normalized.indexOf('<') >= 0 || normalized.indexOf('>') >= 0
                || normalized.indexOf('|') >= 0) {
            throw new IOException("路径包含 Windows 不允许的字符：" + abbreviate(normalized));
        }
        String[] parts = normalized.split("/");
        StringBuilder safe = new StringBuilder();
        for (String part : parts) {
            if (part.length() == 0 || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                throw new IOException("路径不能包含上级目录：" + abbreviate(normalized));
            }
            if(part.endsWith(".")||part.endsWith(" ")||part.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\\..*)?"))
                throw new IOException("路径包含 Windows 保留名称或不明确的结尾："+abbreviate(normalized));
            if (safe.length() > 0) {
                safe.append('/');
            }
            safe.append(part);
        }
        if (safe.length() == 0) {
            throw new IOException("路径不能为空。");
        }
        return safe.toString();
    }

    private static String abbreviate(String path) {
        return path.length() <= 160 ? path : path.substring(0, 160) + "...";
    }
}
