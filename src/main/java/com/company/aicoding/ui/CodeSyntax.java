package com.company.aicoding.ui;

import java.awt.Color;
import java.util.*;
import javax.swing.text.*;
import org.fife.ui.rsyntaxtextarea.*;

/** Language-specific lexers preserve multiline state and never recolor inside literal tokens. */
final class CodeSyntax {
    // VS Code Light+ inspired palette.  Keep these named so language tests can verify
    // semantic roles instead of merely checking that two spans differ.
    static final Color DEFAULT = new Color(30, 41, 59);
    static final Color COMMENT = new Color(0, 128, 0);
    static final Color STRING = new Color(163, 21, 21);
    static final Color KEYWORD = new Color(0, 0, 255);
    static final Color TYPE = new Color(38, 127, 153);
    static final Color METHOD = new Color(121, 94, 38);
    static final Color VARIABLE = new Color(0, 16, 128);
    static final Color NUMBER = new Color(9, 134, 88);
    static final Color ANNOTATION = new Color(175, 0, 219);
    static String language(String path) {
        String ext = path.toLowerCase(Locale.ROOT).replaceAll("^.*\\.", "");
        if (Arrays.asList("html", "htm", "vue").contains(ext)) return "text/html";
        if (Arrays.asList("xml", "svg", "xhtml", "pom").contains(ext)) return "text/xml";
        if (Arrays.asList("js", "jsx", "ts", "tsx").contains(ext)) return "text/javascript";
        if (Arrays.asList("cpp", "hpp", "cc").contains(ext)) return "text/cpp";
        if (ext.equals("cs")) return "text/cs";
        if (ext.equals("py")) return "text/python";
        if (ext.equals("sh")) return "text/unix";
        if (ext.equals("yml") || ext.equals("yaml")) return "text/yaml";
        if (ext.equals("md")) return "text/markdown";
        if (ext.equals("rb")) return "text/ruby";
        if (Arrays.asList("java", "c", "css", "sql", "json", "php", "go", "properties").contains(ext)) return "text/" + ext;
        return "text/plain";
    }
    static void apply(StyledDocument doc, String text, String path) {
        TokenMaker lexer = TokenMakerFactory.getDefaultInstance().getTokenMaker(language(path));
        int state = TokenTypes.NULL, offset = 0, depth = 0;
        for (String line : text.split("\n", -1)) {
            // Diff prefixes are presentation, not source code.
            java.util.regex.Matcher p = java.util.regex.Pattern.compile("^\\s*\\d+  [-+ ] ").matcher(line);
            int prefix = p.find() ? p.end() : 0;
            String code = line.substring(prefix);
            Segment segment = new Segment(code.toCharArray(), 0, code.length());
            org.fife.ui.rsyntaxtextarea.Token token = lexer.getTokenList(segment, state, offset + prefix);
            List<org.fife.ui.rsyntaxtextarea.Token> tokens = new ArrayList<org.fife.ui.rsyntaxtextarea.Token>();
            for (org.fife.ui.rsyntaxtextarea.Token current = token;
                 current != null && current.isPaintable(); current = current.getNextToken()) {
                tokens.add(current);
            }
            for (int index = 0; index < tokens.size(); index++) {
                token = tokens.get(index);
                Color color = color(token, tokens, index, "text/java".equals(language(path)));
                String value = token.getLexeme();
                if (token.getType() == TokenTypes.SEPARATOR && value.length() == 1 && "{}()[]".contains(value)) {
                    if ("})]".contains(value)) depth = Math.max(0, depth - 1);
                    color = new Color[]{new Color(142,91,0), new Color(130,55,170), new Color(0,117,150)}[depth % 3];
                    if ("{([".contains(value)) depth++;
                }
                if (color != null) {
                    SimpleAttributeSet a = new SimpleAttributeSet();
                    StyleConstants.setForeground(a, color);
                    doc.setCharacterAttributes(token.getOffset(), token.length(), a, false);
                }
            }
            state = lexer.getLastTokenTypeOnLine(segment, state);
            offset += line.length() + 1;
        }
    }
    private static Color color(org.fife.ui.rsyntaxtextarea.Token token,
                               List<org.fife.ui.rsyntaxtextarea.Token> tokens,
                               int index, boolean java) {
        if (token.isComment()) return COMMENT;
        switch (token.getType()) {
            case TokenTypes.LITERAL_STRING_DOUBLE_QUOTE:
            case TokenTypes.LITERAL_CHAR:
            case TokenTypes.MARKUP_TAG_ATTRIBUTE_VALUE:
            case TokenTypes.ERROR_STRING_DOUBLE:
            case TokenTypes.ERROR_CHAR: return STRING;
            case TokenTypes.RESERVED_WORD:
            case TokenTypes.RESERVED_WORD_2:
            case TokenTypes.LITERAL_BOOLEAN: return KEYWORD;
            case TokenTypes.DATA_TYPE: return TYPE;
            case TokenTypes.FUNCTION:
                String function = token.getLexeme();
                return java && function.length() > 0 && Character.isUpperCase(function.charAt(0)) ? TYPE : METHOD;
            case TokenTypes.ANNOTATION: return ANNOTATION;
            case TokenTypes.LITERAL_NUMBER_DECIMAL_INT:
            case TokenTypes.LITERAL_NUMBER_FLOAT:
            case TokenTypes.LITERAL_NUMBER_HEXADECIMAL: return NUMBER;
            case TokenTypes.MARKUP_TAG_NAME:
            case TokenTypes.MARKUP_TAG_DELIMITER: return new Color(128,50,115);
            case TokenTypes.MARKUP_TAG_ATTRIBUTE: return new Color(0,95,145);
            case TokenTypes.IDENTIFIER:
                String s = token.getLexeme();
                if (!java) return !s.isEmpty() && Character.isUpperCase(s.charAt(0)) ? TYPE : VARIABLE;
                // Java's lexical token maker intentionally does not attempt semantic
                // classification.  Add the stable distinctions an editor can infer
                // without compiling: TypeName, methodCall(...), and variables/fields.
                org.fife.ui.rsyntaxtextarea.Token next = significant(tokens, index, 1);
                if (next != null && "(".equals(next.getLexeme())) return METHOD;
                org.fife.ui.rsyntaxtextarea.Token previous = significant(tokens, index, -1);
                if (previous != null && "@".equals(previous.getLexeme())) return ANNOTATION;
                if (!s.isEmpty() && Character.isUpperCase(s.charAt(0))) return TYPE;
                return VARIABLE;
            default: return null;
        }
    }

    private static org.fife.ui.rsyntaxtextarea.Token significant(
            List<org.fife.ui.rsyntaxtextarea.Token> tokens, int index, int direction) {
        for (int cursor = index + direction; cursor >= 0 && cursor < tokens.size(); cursor += direction) {
            org.fife.ui.rsyntaxtextarea.Token candidate = tokens.get(cursor);
            if (!candidate.isWhitespace() && !candidate.isComment()) return candidate;
        }
        return null;
    }
}
