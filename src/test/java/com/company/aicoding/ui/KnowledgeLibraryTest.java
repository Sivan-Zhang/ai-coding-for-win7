package com.company.aicoding.ui;
import org.junit.*;import org.junit.rules.TemporaryFolder;import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.io.*;import java.util.*;
import org.apache.poi.xwpf.usermodel.*;import org.apache.poi.xssf.usermodel.XSSFWorkbook;import org.apache.poi.xslf.usermodel.*;import org.apache.pdfbox.pdmodel.*;import org.apache.pdfbox.pdmodel.font.PDType1Font;
import static org.junit.Assert.*;
public class KnowledgeLibraryTest {
 @Rule public TemporaryFolder temp=new TemporaryFolder();
 private Path kb;@Before public void setup()throws Exception{kb=temp.newFolder("kb").toPath();Files.write(kb.resolve("retrieval.properties"),"embedding.url=http://127.0.0.1:0/embeddings".getBytes(StandardCharsets.US_ASCII));}
 @Test public void snapshotsRenameDisableAndDeleteNeverTouchOriginal()throws Exception{
  Path original=temp.newFile("policy.txt").toPath();Files.write(original,"差旅审批必须提交发票。\n第二行：由部门负责人审批。".getBytes(StandardCharsets.UTF_8));
  KnowledgeLibrary.Document d=KnowledgeLibrary.importFile(kb,original.toFile(),"行政制度");assertTrue(Files.exists(KnowledgeLibrary.snapshot(kb,d)));assertEquals(1,KnowledgeLibrary.list(kb).size());
  KnowledgeIndex.Result result=KnowledgeIndex.search(kb,"差旅审批",true);assertFalse(result.citations.isEmpty());assertEquals(d.id,result.citations.get(0).documentId);assertTrue(result.citations.get(0).location.contains("原文第1"));
  d.name="差旅管理制度";d.enabled=false;KnowledgeLibrary.save(kb,d);assertTrue(KnowledgeIndex.search(kb,"差旅审批",true).citations.isEmpty());
  d.enabled=true;KnowledgeLibrary.save(kb,d);assertEquals("差旅管理制度",KnowledgeIndex.search(kb,"差旅审批",true).citations.get(0).name);
  KnowledgeLibrary.delete(kb,d);assertTrue(Files.exists(original));assertTrue(KnowledgeLibrary.list(kb).isEmpty());assertTrue(KnowledgeIndex.search(kb,"差旅审批",true).citations.isEmpty());
 }
 @Test public void wordAndSpreadsheetHaveRealCoordinates()throws Exception{
  File word=temp.newFile("制度.docx");try(XWPFDocument document=new XWPFDocument();OutputStream out=Files.newOutputStream(word.toPath())){document.createParagraph().createRun().setText("报销材料须附审批单");document.createParagraph().createRun().setText("差旅审批由主管负责");document.write(out);}
  KnowledgeLibrary.Document d=KnowledgeLibrary.importFile(kb,word,"制度");assertEquals("Word 正文第2段",d.segments.get(1).location);assertTrue(KnowledgeIndex.search(kb,"差旅审批",true).citations.get(0).location.contains("第2段"));
  File excel=temp.newFile("金额.xlsx");try(XSSFWorkbook book=new XSSFWorkbook();OutputStream out=Files.newOutputStream(excel.toPath())){book.createSheet("费用").createRow(5).createCell(2).setCellValue("出差补贴每日100元");book.write(out);}
  KnowledgeLibrary.Document sheet=KnowledgeLibrary.importFile(kb,excel,"制度");assertTrue(sheet.segments.get(0).location.contains("费用"));assertTrue(sheet.segments.get(0).location.contains("第6行"));assertTrue(sheet.segments.get(0).text.contains("C6"));
 }
 @Test public void pdfAndSlidesKeepPageNumbers()throws Exception{
  File pdf=temp.newFile("manual.pdf");try(PDDocument document=new PDDocument()){PDPage page=new PDPage();document.addPage(page);try(PDPageContentStream stream=new PDPageContentStream(document,page)){stream.beginText();stream.setFont(PDType1Font.HELVETICA,12);stream.newLineAtOffset(50,700);stream.showText("vacation policy approval");stream.endText();}document.save(pdf);}
  assertEquals("PDF 第1页",KnowledgeLibrary.importFile(kb,pdf,"制度").segments.get(0).location);
  File ppt=temp.newFile("汇报.pptx");try(XMLSlideShow slides=new XMLSlideShow();OutputStream out=Files.newOutputStream(ppt.toPath())){slides.createSlide().createTextBox().setText("年度工作总结");slides.write(out);}
  assertEquals("幻灯片第1页",KnowledgeLibrary.importFile(kb,ppt,"汇报").segments.get(0).location);
 }
 @Test public void citationsRejectUnknownOrMissingEvidence()throws Exception{
  KnowledgeLibrary.Citation c=new KnowledgeLibrary.Citation();c.number=1;c.name="制度";List<KnowledgeLibrary.Citation> sources=Collections.singletonList(c);
  assertEquals(1,KnowledgeAnswers.citations("需要审批[1]",sources).size());assertTrue(KnowledgeAnswers.citations("知识库中未找到足够依据",sources).isEmpty());
  for(String answer:Arrays.asList("需要审批[9]","需要审批")){try{KnowledgeAnswers.citations(answer,sources);fail("Unverifiable answer accepted");}catch(IOException expected){}}
 }
 @Test public void placeholderNamesCoverAllModesAndManualNamesArePreserved(){
  for(String title:Arrays.asList("新建对话","新对话","新办公对话","数据库新对话"))assertTrue(ConversationTitles.isPlaceholder(title));assertFalse(ConversationTitles.isPlaceholder("行政工作总结"));assertEquals("帮我整理年度总结",ConversationTitles.fromMessage("帮我整理年度总结"));
 }
 @Test public void knowledgeModesAreExclusiveAndOffStopsAutomaticRetrieval()throws Exception{
  String previous=System.getProperty("user.home");try{System.setProperty("user.home",temp.newFolder("user").getAbsolutePath());
   Files.createDirectories(KnowledgeLibrary.home());Files.write(KnowledgeLibrary.home().resolve("retrieval.properties"),"embedding.url=http://127.0.0.1:0/embeddings".getBytes(StandardCharsets.US_ASCII));
   Path file=temp.newFile("rules.txt").toPath();Files.write(file,"差旅审批需提交申请。".getBytes(StandardCharsets.UTF_8));KnowledgeLibrary.importFile(KnowledgeLibrary.home(),file.toFile(),"制度");
   assertFalse(Files.exists(KnowledgeLibrary.home().resolve("enabled")));
   assertEquals(LocalKnowledge.Mode.REFERENCE,LocalKnowledge.mode());
   assertFalse(KnowledgeIndex.search(KnowledgeLibrary.home(),"差旅审批").citations.isEmpty());
   LocalKnowledge.setMode(LocalKnowledge.Mode.REFERENCE);assertEquals(LocalKnowledge.Mode.REFERENCE,LocalKnowledge.mode());assertFalse(LocalKnowledge.strict());assertFalse(KnowledgeIndex.search(KnowledgeLibrary.home(),"差旅审批").citations.isEmpty());
   LocalKnowledge.setMode(LocalKnowledge.Mode.ONLY);assertEquals(LocalKnowledge.Mode.ONLY,LocalKnowledge.mode());assertTrue(LocalKnowledge.strict());assertFalse(Files.exists(KnowledgeLibrary.home().resolve("enabled")));assertFalse(KnowledgeIndex.search(KnowledgeLibrary.home(),"差旅审批",true).citations.isEmpty());
   LocalKnowledge.setMode(LocalKnowledge.Mode.OFF);assertEquals(LocalKnowledge.Mode.OFF,LocalKnowledge.mode());assertTrue(Files.exists(KnowledgeLibrary.home().resolve("off")));assertFalse(LocalKnowledge.strict());assertTrue(KnowledgeIndex.search(KnowledgeLibrary.home(),"差旅审批").citations.isEmpty());
  }finally{System.setProperty("user.home",previous);}
 }
}
