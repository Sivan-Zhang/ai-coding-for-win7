package com.company.aicoding.search;

import com.company.aicoding.project.ProjectScanner;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ProjectSearchService {
    private final ProjectScanner scanner = new ProjectScanner();

    public List<SearchResult> search(File projectRoot, List<String> rawQueries, int limit) throws IOException {
        List<String> queries = normalizeQueries(rawQueries);
        List<SearchResult> results = new ArrayList<SearchResult>();
        collect(projectRoot.getCanonicalFile(), projectRoot.getCanonicalFile(), queries, results);
        Collections.sort(results, new Comparator<SearchResult>() {
            @Override
            public int compare(SearchResult left, SearchResult right) {
                int score = Integer.compare(right.getScore(), left.getScore());
                if (score != 0) {
                    return score;
                }
                return left.getRelativePath().compareToIgnoreCase(right.getRelativePath());
            }
        });
        if (results.size() > limit) {
            return new ArrayList<SearchResult>(results.subList(0, limit));
        }
        return results;
    }

    public List<String> fallbackQueries(String text) {
        Set<String> result = new LinkedHashSet<String>();
        if (text == null) {
            return new ArrayList<String>();
        }
        String[] parts = text.split("[^A-Za-z0-9_\\u4e00-\\u9fa5]+");
        for (String part : parts) {
            String value = part.trim();
            if (value.length() >= 2 && result.size() < 8) {
                result.add(value);
            }
        }
        return new ArrayList<String>(result);
    }

    private void collect(File root, File file, List<String> queries, List<SearchResult> results) throws IOException {
        if (file.isDirectory()) {
            String name = file.getName().toLowerCase(Locale.ENGLISH);
            if (".svn".equals(name) || ".git".equals(name) || ".idea".equals(name) || ".codewise-drafts".equals(name) || name.startsWith(".codewise-operations") || name.startsWith(".codewise-tool-cache") || name.startsWith(".codewise-web-cache") || name.startsWith(".codewise-command-logs") || name.startsWith(".codewise-document-cache")
                    || "target".equals(name) || "node_modules".equals(name)
                    || "dist".equals(name) || "logs".equals(name) || "build".equals(name)
                    || "out".equals(name)) {
                return;
            }
            File[] children = file.listFiles();
            if (children == null) {
                return;
            }
            for (File child : children) {
                collect(root, child, queries, results);
            }
            return;
        }

        if (!scanner.isSupportedCodeFile(file)) {
            return;
        }
        String relativePath = root.toURI().relativize(file.getCanonicalFile().toURI()).getPath();
        int score = score(relativePath, file, queries);
        if (score > 0) {
            results.add(new SearchResult(file.getCanonicalFile(), relativePath, score));
        }
    }

    private int score(String relativePath, File file, List<String> queries) {
        String pathLower = relativePath.toLowerCase(Locale.ENGLISH);
        String contentLower = "";
        try {
            if (file.length() <= 300000L) {
                contentLower = new String(Files.readAllBytes(file.toPath()), Charset.forName("UTF-8"))
                        .toLowerCase(Locale.ENGLISH);
            }
        } catch (Exception ignored) {
        }
        int score = 0;
        for (String query : queries) {
            String q = query.toLowerCase(Locale.ENGLISH);
            if (pathLower.contains(q)) {
                score += 20;
            }
            if (contentLower.contains(q)) {
                score += 5;
            }
        }
        return score;
    }

    private List<String> normalizeQueries(List<String> rawQueries) {
        Set<String> result = new LinkedHashSet<String>();
        if (rawQueries != null) {
            for (String query : rawQueries) {
                if (query != null && query.trim().length() > 0) {
                    result.add(query.trim());
                }
            }
        }
        return new ArrayList<String>(result);
    }
}
