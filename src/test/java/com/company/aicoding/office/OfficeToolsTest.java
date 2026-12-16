package com.company.aicoding.office;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.io.*;
import java.nio.file.*;
import static org.junit.Assert.*;

public class OfficeToolsTest {
    @Test public void routesChineseJoinedOfficeNames(){assertTrue(OfficeTools.isOfficeRequest("帮我生成Word、Excel和PPT文件"));assertTrue(OfficeTools.isOfficeRequest("修改这个PPT"));assertFalse(OfficeTools.isOfficeRequest("修改password字段"));}
    @Rule public TemporaryFolder temp=new TemporaryFolder();
    private final OfficeTools tools=new OfficeTools();
    @Test public void wordIncrementalAndFailedBatchPreservesOriginal()throws Exception{
        File root=temp.newFolder(),f=new File(root,"报告.docx");
        tools.write(root,f,"{\"create\":true,\"operations\":[{\"op\":\"paragraph\",\"heading\":1,\"text\":\"第二章\"},{\"op\":\"paragraph\",\"text\":\"原内容\"}]}");
        tools.write(root,f,"{\"inPlace\":true,\"operations\":[{\"op\":\"replaceParagraph\",\"index\":1,\"text\":\"更新内容\"}]}");
        assertTrue(tools.read(f,0,5).contains("更新内容"));byte[] before=Files.readAllBytes(f.toPath());
        try{tools.write(root,f,"{\"inPlace\":true,\"operations\":[{\"op\":\"replaceParagraph\",\"index\":1,\"text\":\"不能写入\"},{\"op\":\"bad\"}]}");fail();}catch(IOException expected){}
        assertArrayEquals(before,Files.readAllBytes(f.toPath()));assertEquals(1,new File(root,".codewise-office-backups").list().length);
    }
    @Test public void workbookFormulaAndRange()throws Exception{
        File root=temp.newFolder(),f=new File(root,"统计.xlsx");
        tools.write(root,f,"{\"create\":true,\"operations\":[{\"op\":\"cells\",\"start\":\"A1\",\"rows\":[[\"值\",\"合计\"],[2,\"=A2+3\"]]}]}");
        try(org.apache.poi.xssf.usermodel.XSSFWorkbook book=OfficeTools.loadBook(f)){assertEquals(5,book.getSheetAt(0).getRow(1).getCell(1).getNumericCellValue(),.01);}
        assertTrue(tools.read(f,1,1).contains("=A2+3"));
    }
    @Test public void slidesIncrementAndRenderWithJava()throws Exception{
        File root=temp.newFolder(),f=new File(root,"汇报.pptx");
        tools.write(root,f,"{\"create\":true,\"operations\":[{\"op\":\"slide\",\"title\":\"设备报告\",\"text\":\"测试内容\"}]}");
        tools.write(root,f,"{\"inPlace\":true,\"operations\":[{\"op\":\"slide\",\"title\":\"第二页\",\"text\":\"补充内容\"}]}");
        assertTrue(tools.read(f,1,1).contains("第二页"));assertFalse(tools.read(f,1,1).contains("测试内容"));
        try(org.apache.poi.xslf.usermodel.XMLSlideShow deck=OfficeTools.loadDeck(f)){assertEquals(2,deck.getSlides().size());java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(960,540,1);java.awt.Graphics2D g=image.createGraphics();try{deck.getSlides().get(0).draw(g);}finally{g.dispose();}}
    }
    @Test public void rejectsTraversalAndDuplicateCreate()throws Exception{
        File root=temp.newFolder();try{OfficeTools.resolve(root,"../outside.docx");fail();}catch(IOException expected){}
        File f=new File(root,"a.docx");String json="{\"create\":true,\"operations\":[{\"op\":\"paragraph\",\"text\":\"a\"}]}";tools.write(root,f,json);
        try{tools.write(root,f,json);fail();}catch(IOException expected){}assertTrue(tools.read(f,0,1).contains("a"));
    }
    @Test public void headingLookupAndCellModification()throws Exception{
        File root=temp.newFolder(),f=new File(root,"章节.docx");tools.write(root,f,"{\"create\":true,\"operations\":[{\"op\":\"paragraph\",\"heading\":1,\"text\":\"第二章 计划\"},{\"op\":\"table\",\"rows\":[[\"负责人\",\"时间\"],[\"待定\",\"待定\"]]}]}");
        com.company.aicoding.agent.AgentAction action=new com.company.aicoding.agent.AgentAction();action.setAction("officeRead");action.setPaths(java.util.Collections.singletonList(f.getName()));action.setQuery("outline");assertTrue(tools.execute(root,action).contains("paragraph 0"));action.setQuery("find:计划");assertTrue(tools.execute(root,action).contains("第二章"));
        tools.write(root,f,"{\"inPlace\":true,\"operations\":[{\"op\":\"tableCell\",\"table\":0,\"row\":1,\"column\":0,\"text\":\"张三\"}]}");assertTrue(tools.read(f,0,2).contains("张三"));
    }
    @Test public void generatedTemplatesAreRealEditableFiles()throws Exception{
        File root=temp.newFolder();OfficeTemplates.export(root);assertEquals(7,root.listFiles(File::isFile).length);
        for(String theme:new String[]{"blue","minimal","dark"})try(org.apache.poi.xslf.usermodel.XMLSlideShow deck=OfficeTools.loadDeck(new File(root,"PPT-"+theme+".pptx"))){assertEquals(3,deck.getSlides().size());java.awt.Graphics2D g=new java.awt.image.BufferedImage(960,540,1).createGraphics();try{deck.getSlides().get(1).draw(g);}finally{g.dispose();}}
    }
}
