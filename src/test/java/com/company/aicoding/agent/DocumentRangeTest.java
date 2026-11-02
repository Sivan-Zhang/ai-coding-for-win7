package com.company.aicoding.agent;
import org.junit.*;import org.junit.rules.TemporaryFolder;import java.io.*;import static org.junit.Assert.*;
public class DocumentRangeTest {
 @Rule public TemporaryFolder temp=new TemporaryFolder();
 @Test public void readsLaterWordParagraphsWithoutRepeatingFirstExcerpt()throws Exception{
  File root=temp.newFolder("project"),file=new File(root,"guide.docx");
  try(org.apache.poi.xwpf.usermodel.XWPFDocument doc=new org.apache.poi.xwpf.usermodel.XWPFDocument();OutputStream out=new FileOutputStream(file)){
   for(int i=0;i<220;i++)doc.createParagraph().createRun().setText(String.format("Paragraph-%03d",i));doc.write(out);
  }
  String range=new ProjectAgentTools(0).readFileRange(root,"guide.docx",150,153);
  assertTrue(range.contains("Paragraph-150"));assertFalse(range.contains("Paragraph-001"));assertTrue(new File(root,".codewise-document-cache").isDirectory());
 }
}
