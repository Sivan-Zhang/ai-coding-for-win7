package com.company.aicoding.agent;

import com.company.aicoding.project.FileContextReader;
import com.company.aicoding.project.ProjectPaths;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AutoModifyTargetResolver {
    private static final Pattern TOOL_HEADER = Pattern.compile(
            "^=== (?:FILE|OUTLINE|SYMBOL|FILE RANGE|MATCH) (.+?)(?: lines .*)? ===$");
    private static final Pattern SEARCH_RESULT = Pattern.compile("^(.+?)\\s+score=\\d+.*$");

    public List<String> collectObservedFiles(File projectRoot, AgentAction action, String toolResult) throws IOException {
        Set<String> paths = new LinkedHashSet<String>();
        if (projectRoot == null) {
            return new ArrayList<String>();
        }
        File canonicalRoot = projectRoot.getCanonicalFile();
        if (action != null && isPathBearingAction(action.getAction())) {
            addExistingFiles(canonicalRoot, action.getPaths(), paths);
        }
        collectFromToolResult(canonicalRoot, toolResult, paths);
        return new ArrayList<String>(paths);
    }

    private boolean isPathBearingAction(String actionName) {
        if (actionName == null) {
            return false;
        }
        String normalized = actionName.trim();
        return "readFiles".equals(normalized)
                || "readFileRange".equals(normalized)
                || "readSymbol".equals(normalized)
                || "readAroundText".equals(normalized)
                || "fileOutline".equals(normalized);
    }

    private void collectFromToolResult(File canonicalRoot, String toolResult, Set<String> paths) throws IOException {
        if (toolResult == null || toolResult.trim().length() == 0) {
            return;
        }
        String[] lines = toolResult.split("\\r?\\n");
        for (int i = 0; i < lines.length && paths.size() < 8; i++) {
            String line = lines[i] == null ? "" : lines[i].trim();
            if (line.length() == 0) {
                continue;
            }
            Matcher headerMatcher = TOOL_HEADER.matcher(line);
            if (headerMatcher.matches()) {
                addExistingFile(canonicalRoot, headerMatcher.group(1), paths);
                continue;
            }
            Matcher searchMatcher = SEARCH_RESULT.matcher(line);
            if (searchMatcher.matches()) {
                addExistingFile(canonicalRoot, searchMatcher.group(1), paths);
                continue;
            }
            if (looksLikePlainPath(line)) {
                addExistingFile(canonicalRoot, line, paths);
            }
        }
    }

    private boolean looksLikePlainPath(String line) {
        return line.indexOf('.') > 0
                && line.indexOf(':') < 0
                && !line.startsWith("SKIP ")
                && !line.startsWith("[")
                && line.indexOf(' ') < 0
                && line.indexOf('\t') < 0;
    }

    private void addExistingFiles(File canonicalRoot, List<String> candidates, Set<String> paths) throws IOException {
        if (candidates == null) {
            return;
        }
        for (String candidate : candidates) {
            addExistingFile(canonicalRoot, candidate, paths);
        }
    }

    private void addExistingFile(File canonicalRoot, String candidate, Set<String> paths) throws IOException {
        if (candidate == null || candidate.trim().length() == 0 || paths.size() >= 8) {
            return;
        }
        try {
            String normalized = ProjectPaths.normalizeSafeRelativeFilePath(canonicalRoot, candidate).trim();
            File file = new File(canonicalRoot, normalized).getCanonicalFile();
            FileContextReader.ensureInsideRoot(canonicalRoot, file);
            if (file.isFile()) {
                paths.add(canonicalRoot.toURI().relativize(file.toURI()).getPath());
            }
        } catch (IOException ignored) {
            // Tool output can contain arbitrary source text. Only valid project paths become targets.
        }
    }
}
