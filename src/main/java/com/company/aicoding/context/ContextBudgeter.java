package com.company.aicoding.context;

public final class ContextBudgeter {
    private ContextBudgeter() {
    }

    public static String fit(String value, int maxChars) {
        if (value == null || maxChars <= 0 || value.length() <= maxChars) {
            return value == null ? "" : value;
        }
        if (maxChars < 120) {
            return value.substring(value.length() - maxChars);
        }
        int head = Math.min(2000, maxChars / 3);
        int tail = maxChars - head - 80;
        if (tail < 1) {
            return value.substring(value.length() - maxChars);
        }
        return value.substring(0, head)
                + "\n...[上下文中间内容已裁剪，保留摘要开头和最新内容]...\n"
                + value.substring(value.length() - tail);
    }

    /** Keeps the task header and newest complete tool observations together. */
    public static String fitAgentObservations(String value, int maxChars) {
        if (value == null || maxChars <= 0 || value.length() <= maxChars) {
            return value == null ? "" : value;
        }
        String marker = "\n--- turn ";
        String[] sections = value.split("(?=" + java.util.regex.Pattern.quote(marker) + ")");
        StringBuilder result = new StringBuilder();
        if (sections.length > 0) {
            result.append(sections[0]);
        }
        int index = sections.length - 1;
        while (index > 0) {
            String section = sections[index];
            int extra = section.length() + (result.length() == 0 ? 0 : 1);
            if (result.length() + extra > maxChars - 30) {
                break;
            }
            result.append('\n').append(section);
            index--;
        }
        if (index > 0) {
            result.insert(0, "[较早的工具观察已裁剪，保留任务摘要和最近结果]\n");
        }
        if (result.length() <= maxChars) {
            return result.toString();
        }
        int separatorLength = 45;
        int head = Math.max(1, Math.min(2000, maxChars / 3));
        int tail = maxChars - head - separatorLength;
        if (tail <= 0) {
            return result.substring(0, Math.min(maxChars, result.length()));
        }
        return result.substring(0, head)
                + "\n...[中间工具观察已裁剪]...\n"
                + result.substring(Math.max(head, result.length() - tail));
    }
}
