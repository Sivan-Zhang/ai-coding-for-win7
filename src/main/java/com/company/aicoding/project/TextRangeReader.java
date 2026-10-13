package com.company.aicoding.project;

import java.io.*;
import java.nio.charset.*;

/** Reads only the requested lines, without materializing the entire source file. */
public final class TextRangeReader {
    public static String read(File file, String path, int start, int end, int budget) throws IOException {
        if (!ProjectFileTypes.isEditableTextFile(file)) throw new IOException("该文件不是支持的文本文件，请用 readFiles 读取文档附件");
        try { return read(file, path, start, end, budget, StandardCharsets.UTF_8); }
        catch (CharacterCodingException ex) { return read(file, path, start, end, budget, Charset.forName("GB18030")); }
    }
    private static String read(File file, String path, int start, int end, int budget, Charset fallback) throws IOException {
        try (PushbackInputStream input = new PushbackInputStream(new FileInputStream(file), 3)) {
            byte[] bom = new byte[3]; int n = input.read(bom), skip = 0;
            Charset charset = fallback;
            if (n >= 3 && (bom[0]&255) == 239 && (bom[1]&255) == 187 && (bom[2]&255) == 191) skip = 3;
            else if (n >= 2 && (bom[0]&255) == 255 && (bom[1]&255) == 254) { charset = StandardCharsets.UTF_16LE; skip = 2; }
            else if (n >= 2 && (bom[0]&255) == 254 && (bom[1]&255) == 255) { charset = StandardCharsets.UTF_16BE; skip = 2; }
            if (n > skip) input.unread(bom, skip, n - skip);
            Reader reader = new BufferedReader(new InputStreamReader(input,
                    charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)));
            StringBuilder result = new StringBuilder("=== FILE RANGE " + path + " lines " + start + "-" + end + " ===\n");
            StringBuilder row = new StringBuilder();
            int line = 1, ch;
            while ((ch = reader.read()) != -1) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("读取已中断");
                if (ch == '\r') continue;
                if (line >= start && ch != '\n') {
                    if (row.length() >= budget) {
                        if (result.indexOf("\n") < result.length() - 1)
                            return result.append("NEXT_LINE=").append(line).append("，请继续调用 readFileRange。\n").toString();
                        return result.append(line).append(": ").append(row)
                                .append("\n[本行过长，仅显示行首；本行未完整读取，请拆分超长行后重试。]\n").toString();
                    }
                    row.append((char)ch);
                }
                if (ch == '\n') {
                    if (line >= start) {
                        if (result.length() + row.length() + 20 > budget && result.indexOf("\n") < result.length() - 1)
                            return result.append("\nNEXT_LINE=").append(line).append("，请继续调用 readFileRange。\n").toString();
                        result.append(line).append(": ").append(row).append('\n');
                        row.setLength(0);
                    }
                    line++;
                    if (line > end) return result.append("NEXT_LINE=").append(line).append("，如需后文请继续读取。\n").toString();
                }
            }
            if (line >= start && row.length() > 0) result.append(line).append(": ").append(row).append('\n');
            return result.append("EOF（文件结束）\n").toString();
        }
    }
}
