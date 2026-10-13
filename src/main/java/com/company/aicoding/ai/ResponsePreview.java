package com.company.aicoding.ai;

import java.util.LinkedHashMap;
import java.util.Map;

/** Extracts displayable top-level text from incomplete JSON without exposing SQL/tool arguments. */
public final class ResponsePreview {
    private ResponsePreview() { }
    public static String text(String raw) {
        String value = raw.trim();
        if (value.startsWith("```")) {
            int newline = value.indexOf('\n');
            if (newline < 0) return "";
            value = value.substring(newline + 1).trim();
        }
        if (!value.startsWith("{")) return value;
        Map<String,String> fields = new LinkedHashMap<>();
        int depth = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '{' || c == '[') depth++;
            else if (c == '}' || c == ']') depth--;
            else if (c == '"') {
                int end = endQuote(value, i + 1);
                if (end < 0) break;
                String key = decode(value.substring(i + 1, end));
                i = end;
                int at = end + 1;
                while (at < value.length() && Character.isWhitespace(value.charAt(at))) at++;
                if (depth != 1 || at >= value.length() || value.charAt(at) != ':') continue;
                at++;
                while (at < value.length() && Character.isWhitespace(value.charAt(at))) at++;
                if (at >= value.length() || value.charAt(at) != '"') continue;
                int finish = endQuote(value, at + 1);
                fields.put(key, decode(value.substring(at + 1, finish < 0 ? value.length() : finish)));
                if (finish < 0) break;
                i = finish;
            }
        }
        if ("finish".equals(fields.get("action"))) return fields.getOrDefault("message", "");
        return fields.getOrDefault("summary", "");
    }
    private static int endQuote(String value, int start) {
        for (int i = start; i < value.length(); i++) {
            if (value.charAt(i) == '\\') i++;
            else if (value.charAt(i) == '"') return i;
        }
        return -1;
    }
    private static String decode(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\') { result.append(c); continue; }
            if (++i >= value.length()) break;
            c = value.charAt(i);
            if (c == 'u') {
                if (i + 4 >= value.length()) break;
                try { result.append((char)Integer.parseInt(value.substring(i + 1, i + 5), 16)); }
                catch (NumberFormatException ignored) { break; }
                i += 4;
            } else result.append(c == 'n' ? '\n' : c == 'r' ? '\r' : c == 't' ? '\t' : c == 'b' ? '\b' : c == 'f' ? '\f' : c);
        }
        return result.toString();
    }
}
