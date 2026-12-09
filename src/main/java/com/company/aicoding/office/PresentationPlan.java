package com.company.aicoding.office;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Turns semantic page content into concrete layouts shared by blank decks and built-in templates. */
final class PresentationPlan {
    private PresentationPlan() {}

    static List<ObjectNode> prepare(JsonNode pages, int limit) throws IOException {
        if (!pages.isArray() || pages.isEmpty() || pages.size() > limit) {
            throw new IOException("请提供 1–" + limit + " 页内容");
        }
        List<ObjectNode> result = new ArrayList<>();
        for (int i = 0; i < pages.size(); i++) {
            try {
                result.addAll(preparePage(pages.get(i)));
            } catch (IOException ex) {
                throw new IOException("方案第 " + (i + 1) + " 页：" + ex.getMessage(), ex);
            }
            if (result.size() > limit) throw new IOException("自动拆页后超过 " + limit + " 页，请按章节分成多个文件");
        }
        return result;
    }

    private static List<ObjectNode> preparePage(JsonNode input) throws IOException {
        if (!input.isObject() || !hasText(input, "title")) throw new IOException("请提供 title");
        String title = input.path("title").asText().trim();
        require(title.codePointCount(0, title.length()) <= 120, "标题超出版式容量，请精简");
        ObjectNode page = input.deepCopy();
        String layout = page.path("layout").asText("auto");
        if (layout.equals("auto") || layout.trim().isEmpty()) {
            layout = chooseLayout(page);
        }
        page.put("layout", layout);
        switch (layout) {
            case "cover":
            case "section":
                return Collections.singletonList(page);
            case "content":
                return paginateText(page);
            case "takeaway":
                require(hasText(page, "text"), "结论页需要 text");
                return Collections.singletonList(page);
            case "quote":
                require(hasText(page, "quote"), "引文页需要 quote");
                return Collections.singletonList(page);
            case "twoColumn":
                require(hasText(page, "text") && hasText(page, "rightText"), "对照页需要 text 和 rightText");
                return Collections.singletonList(page);
            case "imageRight":
                require(hasText(page, "image"), "图文页需要项目内图片 image");
                return Collections.singletonList(page);
            case "compose":
                require(page.path("columns").isArray() && !page.path("columns").isEmpty(), "组合页需要 columns");
                return Collections.singletonList(page);
            case "table":
                return paginateTable(page);
            case "timeline":
            case "cards":
            case "metrics":
            case "bars":
                return paginateItems(page, layout);
            default:
                throw new IOException("未知版式 " + layout);
        }
    }

    private static String chooseLayout(ObjectNode page) {
        if (hasText(page, "quote")) return "quote";
        if (page.path("steps").isArray()) {
            page.set("items", page.get("steps"));
            return "timeline";
        }
        if (page.path("rows").isArray()) return "table";
        if (page.path("columns").isArray()) return "compose";
        if (hasText(page, "image")) return "imageRight";
        if (hasText(page, "rightText")) return "twoColumn";
        if (page.path("items").isArray()) {
            if ("comparison".equals(page.path("role").asText())) return "bars";
            if ("metrics".equals(page.path("role").asText())) return "metrics";
            return "cards";
        }
        if ("summary".equals(page.path("role").asText()) && hasText(page, "text")
                && !page.hasNonNull("bullets") && page.path("text").asText().length() <= 110) return "takeaway";
        return "content";
    }

    private static List<ObjectNode> paginateText(ObjectNode page) throws IOException {
        List<String> lines = new ArrayList<>();
        if (hasText(page, "text")) Collections.addAll(lines, page.path("text").asText().split("\\R"));
        JsonNode bullets = page.path("bullets");
        if (page.hasNonNull("bullets")) {
            require(bullets.isArray(), "bullets 须为文字数组");
            for (JsonNode bullet : bullets) {
                require(bullet.isTextual() && !bullet.asText().trim().isEmpty(), "每条要点须为非空文字");
                Collections.addAll(lines, bullet.asText().split("\\R"));
            }
        }
        List<String> chunks = new ArrayList<>();
        for (String line : lines) {
            String remaining = line.trim();
            while (remaining.codePointCount(0, remaining.length()) > 96) {
                int split = remaining.offsetByCodePoints(0, 96);
                for (int p = split - 1; p >= remaining.offsetByCodePoints(0, 60); p--) {
                    if ("。！？；，、.!?;, ".indexOf(remaining.charAt(p)) >= 0) {
                        split = p + 1;
                        break;
                    }
                }
                chunks.add(remaining.substring(0, split).trim());
                remaining = remaining.substring(split).trim();
            }
            if (!remaining.isEmpty()) chunks.add(remaining);
        }
        require(!chunks.isEmpty(), "正文需要 text 或 bullets");
        List<ObjectNode> result = new ArrayList<>();
        int offset = 0;
        while (offset < chunks.size()) {
            int end = offset;
            int characters = 0;
            while (end < chunks.size() && end - offset < 4) {
                String chunk = chunks.get(end);
                if (end > offset && characters + chunk.length() > 220) break;
                characters += chunk.length();
                end++;
            }
            ObjectNode part = page.deepCopy();
            part.remove("bullets");
            part.put("text", String.join("\n", chunks.subList(offset, end)));
            result.add(part);
            offset = end;
        }
        return labelParts(result);
    }

    private static List<ObjectNode> paginateTable(ObjectNode page) throws IOException {
        JsonNode rows = page.path("rows");
        require(rows.isArray() && rows.size() >= 2, "表格需要表头和数据行");
        List<ObjectNode> result = new ArrayList<>();
        for (int start = 1; start < rows.size(); start += 6) {
            ObjectNode part = page.deepCopy();
            ArrayNode slice = part.putArray("rows").add(rows.get(0));
            for (int i = start; i < Math.min(start + 6, rows.size()); i++) slice.add(rows.get(i));
            result.add(part);
        }
        return labelParts(result);
    }

    private static List<ObjectNode> paginateItems(ObjectNode page, String layout) throws IOException {
        JsonNode items = page.path("items");
        require(items.isArray() && !items.isEmpty(), "请提供结构化条目");
        for (JsonNode item : items) {
            require(item.isObject() && hasText(item, "label"), "条目需要 label");
            if ("metrics".equals(layout) || "bars".equals(layout)) {
                require(hasText(item, "value") || item.path("value").isNumber(), "指标需要真实 value");
            } else {
                require(hasText(item, "detail"), "每个条目需要 detail");
            }
        }
        if (items.size() == 1) {
            JsonNode item = items.get(0);
            String line = item.path("label").asText() + "  " + item.path("value").asText()
                    + ("bars".equals(layout) ? page.path("unit").asText() : "");
            String detail = item.path("detail").asText().trim();
            page.put("layout", "content").put("text", detail.isEmpty() ? line.trim() : line.trim() + "\n" + detail);
            return paginateText(page);
        }
        int capacity = "metrics".equals(layout) ? 4 : "timeline".equals(layout) ? 5 : 6;
        int count = (items.size() + capacity - 1) / capacity;
        List<ObjectNode> result = new ArrayList<>();
        for (int partIndex = 0; partIndex < count; partIndex++) {
            ObjectNode part = page.deepCopy();
            ArrayNode slice = part.putArray("items");
            for (int i = partIndex * items.size() / count; i < (partIndex + 1) * items.size() / count; i++) {
                slice.add(items.get(i));
            }
            result.add(part);
        }
        return labelParts(result);
    }

    private static List<ObjectNode> labelParts(List<ObjectNode> pages) {
        for (int i = 1; i < pages.size(); i++) {
            ObjectNode page = pages.get(i);
            page.put("title", page.path("title").asText() + "（续 " + (i + 1) + "）");
        }
        return pages;
    }

    private static boolean hasText(JsonNode node, String name) {
        return node.path(name).isTextual() && !node.path(name).asText().trim().isEmpty();
    }

    private static void require(boolean condition, String message) throws IOException {
        if (!condition) throw new IOException(message);
    }
}
