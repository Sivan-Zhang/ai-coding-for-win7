package com.company.aicoding.office;
import org.junit.Test;import org.apache.poi.xslf.usermodel.*;import org.apache.poi.sl.usermodel.PaintStyle;import com.fasterxml.jackson.databind.ObjectMapper;import java.io.*;import java.nio.file.*;import java.awt.Color;import static org.junit.Assert.*;
public class SlideContrastTest {
 private double linear(int v){double c=v/255d;return c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4);}
 private double luminance(Color c){return .2126*linear(c.getRed())+.7152*linear(c.getGreen())+.0722*linear(c.getBlue());}
 @Test public void sectionTextRemainsReadableInEveryTheme()throws Exception{
  for(String theme:new String[]{"blue","minimal","dark"})try(XMLSlideShow deck=new XMLSlideShow()){
   XSLFSlide slide=deck.createSlide();SlideLayouts.build(new File("."),deck,slide,new ObjectMapper().readTree("{\"layout\":\"section\",\"title\":\"章节标题\",\"text\":\"章节说明\",\"number\":\"01\"}"),theme);Color bg=slide.getBackground().getFillColor();assertNotNull(bg);
   for(XSLFShape shape:slide.getShapes())if(shape instanceof XSLFTextShape)for(XSLFTextParagraph p:((XSLFTextShape)shape).getTextParagraphs())for(XSLFTextRun r:p.getTextRuns()){PaintStyle.SolidPaint paint=(PaintStyle.SolidPaint)r.getFontColor();Color text=paint.getSolidColor().getColor();double a=luminance(bg),b=luminance(text);assertTrue(theme+" unreadable section",(Math.max(a,b)+.05)/(Math.min(a,b)+.05)>=4.5);}
  }
 }
 @Test public void newTextboxDefaultsToLightTextOnDarkPage()throws Exception{
  File root=Files.createTempDirectory("ppt-contrast-").toFile(),file=new File(root,"dark.pptx");new OfficeTools().write(root,file,"{\"create\":true,\"theme\":\"dark\",\"operations\":[{\"op\":\"slide\",\"title\":\"标题\"},{\"op\":\"textbox\",\"slide\":0,\"text\":\"新文本\",\"x\":10,\"y\":10,\"width\":100,\"height\":50}]}");try(XMLSlideShow deck=OfficeTools.loadDeck(file)){XSLFSlide slide=deck.getSlides().get(0);XSLFTextShape shape=(XSLFTextShape)slide.getShapes().get(slide.getShapes().size()-1);Color text=((PaintStyle.SolidPaint)shape.getTextParagraphs().get(0).getTextRuns().get(0).getFontColor()).getSolidColor().getColor();assertTrue(text.getRed()>200);}
 }
}
