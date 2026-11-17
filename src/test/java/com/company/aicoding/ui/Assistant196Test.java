package com.company.aicoding.ui;
import org.junit.*;import java.io.*;import java.nio.file.*;import java.util.*;import javax.swing.*;import javax.swing.text.*;import java.awt.*;
import static org.junit.Assert.*;
public class Assistant196Test {
 @Test public void typeScriptUsesItsOwnLexerAndPlainNumberPrefixesAreNotDiff()throws Exception{
  assertEquals("text/typescript",CodeSyntax.language("service.ts"));assertEquals("text/kotlin",CodeSyntax.language("Demo.kt"));
  String text="1  - /* plain text\npublic class Demo {}";DefaultStyledDocument doc=new DefaultStyledDocument();doc.insertString(0,text,null);CodeSyntax.apply(doc,text,"Demo.java");assertEquals(CodeSyntax.COMMENT,StyleConstants.getForeground(doc.getCharacterElement(text.indexOf("public")).getAttributes()));
 }
 @Test public void codeZoomPreservesSourceDiffBackgroundAndSyntax()throws Exception{
  SwingUtilities.invokeAndWait(()->{FoldableCodePane pane=new FoldableCodePane();pane.setDiffMode(true);pane.setSyntaxPath("Demo.java");String source="    1  - /* removed\n    2  + public class Demo {}\n    3  - */\n";pane.setCodeText(source);float before=pane.getFont().getSize2D();pane.zoomBy(3);assertTrue(pane.getFont().getSize2D()>before);assertEquals(source,pane.getSourceText());int at=pane.getText().indexOf("public");assertEquals(CodeSyntax.KEYWORD,StyleConstants.getForeground(pane.getStyledDocument().getCharacterElement(at).getAttributes()));assertNotEquals(Color.WHITE,StyleConstants.getBackground(pane.getStyledDocument().getCharacterElement(at).getAttributes()));});
 }
 @Test public void tagsSplitChineseAndEnglishDelimiters(){assertEquals(new LinkedHashSet<String>(Arrays.asList("行政","制度","年度")),LocalKnowledge.tags("行政，制度;年度,行政"));}
 @Test public void foldedCommentBoundaryDoesNotRecolorCodeAfterFold()throws Exception{
  final Throwable[] error={null};SwingUtilities.invokeAndWait(()->{try{FoldableCodePane pane=new FoldableCodePane();pane.setSyntaxPath("Demo.java");pane.setCodeText("class Demo { /* intro\n explanation */\n void call() {}\n}\nclass After {}\n");java.lang.reflect.Field field=FoldableCodePane.class.getDeclaredField("collapsedStarts");field.setAccessible(true);((Set<Integer>)field.get(pane)).add(0);java.lang.reflect.Method render=FoldableCodePane.class.getDeclaredMethod("render");render.setAccessible(true);render.invoke(pane);String displayed=pane.getText();assertTrue(displayed.contains("已折叠"));assertEquals(CodeSyntax.KEYWORD,StyleConstants.getForeground(pane.getStyledDocument().getCharacterElement(displayed.indexOf("class After")).getAttributes()));}catch(Throwable ex){error[0]=ex;}});if(error[0]!=null)throw new AssertionError(error[0]);
 }
 @Test public void removedRecentHistoryStaysRemovedAndOriginalRemains()throws Exception{
  String previous=System.getProperty("user.home");Path home=Files.createTempDirectory("recent-test-");try{System.setProperty("user.home",home.toString());File doc=home.resolve("report.docx").toFile();Files.write(doc.toPath(),new byte[]{1,2});RecentDocuments.record(doc,"生成/修改");assertEquals(1,RecentDocuments.list().size());RecentDocuments.rename(doc.getCanonicalPath(),"年度汇报");assertEquals("年度汇报",RecentDocuments.list().get(0).title);RecentDocuments.remove(doc.getCanonicalPath());RecentDocuments.remember(doc);assertTrue(RecentDocuments.list().isEmpty());assertTrue(doc.isFile());RecentDocuments.record(doc,"生成/修改");assertEquals(1,RecentDocuments.list().size());}finally{System.setProperty("user.home",previous);}
 }
}
