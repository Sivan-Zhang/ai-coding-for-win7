package com.company.aicoding.ui;

import org.junit.Test;
import javax.swing.text.*;
import static org.junit.Assert.*;

public class CodeSyntaxTest {
    @Test public void neutralBracketsAndConstantsDoNotPretendToBeTypes()throws Exception{
        String text="class Demo { int count = 1; int MAX_SIZE = 5; Demo() { call(); } }";
        DefaultStyledDocument doc=new DefaultStyledDocument();doc.insertString(0,text,null);CodeSyntax.apply(doc,text,"Demo.java");
        assertColor(doc,text,"int",CodeSyntax.KEYWORD);assertColor(doc,text,"MAX_SIZE",CodeSyntax.VARIABLE);
        assertColor(doc,text,"{",CodeSyntax.DEFAULT);assertColor(doc,text,"call",CodeSyntax.METHOD);
    }
    @Test public void diffDeletionCommentCannotLeakIntoInsertedCode()throws Exception{
        String text="    1  - /* removed comment\n    2  + public class NewCode {}\n    3  - end */\n";
        DefaultStyledDocument doc=new DefaultStyledDocument();doc.insertString(0,text,null);CodeSyntax.apply(doc,text,"Demo.java",true);
        assertColor(doc,text,"public",CodeSyntax.KEYWORD);assertColor(doc,text,"end",CodeSyntax.COMMENT);
    }
    @Test public void plainFilesAndPythonNamesAreNotColoredByCapitalization()throws Exception{
        for(String path:new String[]{"notes.txt","example.py"}){
            String text="ArbitraryName";DefaultStyledDocument doc=new DefaultStyledDocument();doc.insertString(0,text,null);CodeSyntax.apply(doc,text,path);
            assertColor(doc,text,text,CodeSyntax.DEFAULT);
        }
    }
    @Test public void protectsCommentsAndStringsFromKeywords() throws Exception {
        String text = "class Demo { String url = \"http://host/public/123\"; // public 123 String\n}";
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, text, null);
        CodeSyntax.apply(doc, text, "Demo.java");
        assertEquals(CodeSyntax.STRING, StyleConstants.getForeground(doc.getCharacterElement(text.indexOf("public")).getAttributes()));
        assertEquals(CodeSyntax.COMMENT, StyleConstants.getForeground(doc.getCharacterElement(text.lastIndexOf("public")).getAttributes()));
        assertNotEquals(StyleConstants.getForeground(doc.getCharacterElement(0).getAttributes()),
                StyleConstants.getForeground(doc.getCharacterElement(text.indexOf("String")).getAttributes()));
    }
    @Test public void pythonAndSqlHaveTheirOwnComments() throws Exception {
        for (String[] sample : new String[][]{{"demo.py", "# class 12"}, {"demo.sql", "-- SELECT 12"}, {"demo.xml", "<!-- class 12 -->"}}) {
            DefaultStyledDocument doc = new DefaultStyledDocument();
            doc.insertString(0, sample[1], null);
            CodeSyntax.apply(doc, sample[1], sample[0]);
            assertEquals(CodeSyntax.COMMENT, StyleConstants.getForeground(doc.getCharacterElement(4).getAttributes()));
        }
    }

    @Test public void javaUsesTypeMethodFieldAndLiteralColors() throws Exception {
        String text = "@Override public List<String> find(User user) { System.out.println(user.name); return 42; }";
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, text, null);
        CodeSyntax.apply(doc, text, "UserService.java");
        assertColor(doc, text, "Override", CodeSyntax.ANNOTATION);
        assertColor(doc, text, "public", CodeSyntax.KEYWORD);
        assertColor(doc, text, "List", CodeSyntax.TYPE);
        assertColor(doc, text, "String", CodeSyntax.TYPE);
        assertColor(doc, text, "find", CodeSyntax.METHOD);
        assertColor(doc, text, "User", CodeSyntax.TYPE);
        assertColor(doc, text, "user", CodeSyntax.VARIABLE);
        assertColor(doc, text, "System", CodeSyntax.TYPE);
        assertColor(doc, text, "out", CodeSyntax.VARIABLE);
        assertColor(doc, text, "println", CodeSyntax.METHOD);
        assertColor(doc, text, "42", CodeSyntax.NUMBER);
    }

    @Test public void javaDoesNotColorKeywordsInsideMultilineCommentOrTextBlockLikeString() throws Exception {
        String text = "/* public String fake() */\nclass Real { String value = \"public class\"; }";
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, text, null);
        CodeSyntax.apply(doc, text, "Real.java");
        assertColor(doc, text, "public", CodeSyntax.COMMENT);
        assertColor(doc, text, "String", CodeSyntax.COMMENT);
        assertColor(doc, text, "class", CodeSyntax.KEYWORD);
        assertColor(doc, text, "Real", CodeSyntax.TYPE);
        assertColor(doc, text, "public class", CodeSyntax.STRING);
    }

    private static void assertColor(StyledDocument doc, String text, String value, java.awt.Color expected) {
        int offset = text.indexOf(value);
        assertTrue("Missing sample: " + value, offset >= 0);
        assertEquals(value, expected, StyleConstants.getForeground(doc.getCharacterElement(offset).getAttributes()));
    }
}
