package com.company.aicoding.office;
import org.apache.poi.xslf.usermodel.*;
import java.awt.Font;
/** Preview-only substitutions; never persist these changes to the source document. */
public final class PreviewFonts {
 private PreviewFonts(){}
 public static void apply(XSLFSheet sheet){for(XSLFShape shape:sheet.getShapes())apply(shape);}
 private static void apply(XSLFShape shape){
  if(shape instanceof XSLFGroupShape)for(XSLFShape child:((XSLFGroupShape)shape).getShapes())apply(child);
  if(shape instanceof XSLFTextShape)for(XSLFTextParagraph p:((XSLFTextShape)shape).getTextParagraphs())for(XSLFTextRun run:p.getTextRuns()){
   String text=run.getRawText(),family=run.getFontFamily();
   if(text!=null&&new Font(family==null?"Dialog":family,Font.PLAIN,16).canDisplayUpTo(text)!=-1)run.setFontFamily("Dialog");
  }
 }
}
