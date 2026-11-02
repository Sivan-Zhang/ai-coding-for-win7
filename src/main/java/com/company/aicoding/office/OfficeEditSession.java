package com.company.aicoding.office;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.*;
import org.apache.poi.xwpf.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xslf.usermodel.*;
import java.io.*;
import java.nio.file.Files;
import java.security.*;
import java.util.*;

/** Plain editing data, independent from Swing. Writes only changed objects. */
public final class OfficeEditSession {
    public static final class Grid {
        public final String title,kind,sheet;public final int objectIndex;
        public final String[] columns;public final Object[][] values;
        private final Object[][] original;
        Grid(String title,String kind,String sheet,int index,String[] columns,Object[][] values){this.title=title;this.kind=kind;this.sheet=sheet;this.objectIndex=index;this.columns=columns;this.values=values;original=new Object[values.length][];for(int r=0;r<values.length;r++)original[r]=values[r].clone();}
        public boolean editable(int column){return kind.equals("excel")||kind.equals("table")||column==columns.length-1;}
        public void set(int row,int column,Object value){values[row][column]=value==null?"":value;}
        public boolean changed(int row,int column){return !Objects.equals(original[row][column],values[row][column]);}
    }
    public final File file;public final String revision;public final List<Grid> grids=new ArrayList<>();public final List<int[]> wordBlocks=new ArrayList<>();public String note="";
    private OfficeEditSession(File file)throws IOException{this.file=file;revision=hash(file);}
    public static OfficeEditSession load(File file,int page)throws IOException{
        OfficeEditSession session=new OfficeEditSession(file);String ext=file.getName().toLowerCase(Locale.ROOT);
        if(ext.endsWith(".docx"))try(XWPFDocument doc=OfficeTools.loadDoc(file)){
            int pi=0,ti=0;for(IBodyElement body:doc.getBodyElements()){if(body instanceof XWPFParagraph)session.wordBlocks.add(new int[]{0,pi++});else if(body instanceof XWPFTable)session.wordBlocks.add(new int[]{1,ti++});}
            int n=Math.min(5000,doc.getParagraphs().size());Object[][] data=new Object[n][3];for(int i=0;i<n;i++){XWPFParagraph p=doc.getParagraphs().get(i);data[i]=new Object[]{i,p.getStyle()==null?"正文":p.getStyle(),p.getText()};}session.grids.add(new Grid("段落","word","",0,new String[]{"编号","样式","内容"},data));
            int cells=0;for(int t=0;t<doc.getTables().size()&&t<20;t++){XWPFTable table=doc.getTables().get(t);int rows=Math.min(500,table.getRows().size()),cols=0;for(int r=0;r<rows;r++)cols=Math.max(cols,Math.min(50,table.getRow(r).getTableCells().size()));if((cells+=rows*cols)>10000){session.note="表格较多，仅加载部分表格供编辑";break;}Object[][] tableData=new Object[rows][cols];String[] columns=new String[cols];for(int c=0;c<cols;c++)columns[c]="列 "+(c+1);for(int r=0;r<rows;r++)for(int c=0;c<cols;c++)tableData[r][c]=c<table.getRow(r).getTableCells().size()?table.getRow(r).getCell(c).getText():null;session.grids.add(new Grid("表格 "+(t+1),"table","",t,columns,tableData));}
            if(doc.getParagraphs().size()>n)session.note="仅编辑前5000个正文段落，其余内容保持原样";
        }else if(ext.endsWith(".xlsx"))try(XSSFWorkbook book=OfficeTools.loadBook(file)){
            Sheet sheet=book.getSheetAt(page);int rows=Math.min(1000,Math.max(30,sheet.getLastRowNum()+10)),cols=10;for(int r=0;r<rows;r++){Row row=sheet.getRow(r);if(row!=null)cols=Math.max(cols,Math.min(100,row.getLastCellNum()));}String[] names=new String[cols];Object[][] data=new Object[rows][cols];for(int c=0;c<cols;c++)names[c]=org.apache.poi.ss.util.CellReference.convertNumToColString(c);
            for(int r=0;r<rows;r++)for(int c=0;c<cols;c++){Cell cell=sheet.getRow(r)==null?null:sheet.getRow(r).getCell(c);Object value="";if(cell!=null)switch(cell.getCellType()){case NUMERIC:value=cell.getNumericCellValue();break;case BOOLEAN:value=cell.getBooleanCellValue();break;case FORMULA:value="="+cell.getCellFormula();break;case STRING:value=cell.getStringCellValue();break;default:break;}data[r][c]=value;}
            session.grids.add(new Grid(sheet.getSheetName(),"excel",sheet.getSheetName(),page,names,data));session.note="编辑范围：前1000行、100列内；公式以=开头，既有单元格样式保留";
        }else if(ext.endsWith(".pptx"))try(XMLSlideShow deck=OfficeTools.loadDeck(file)){
            List<Object[]> data=new ArrayList<>();List<XSLFShape> shapes=deck.getSlides().get(page).getShapes();for(int i=0;i<shapes.size();i++)if(shapes.get(i) instanceof XSLFTextShape&&!((XSLFTextShape)shapes.get(i)).getText().trim().isEmpty())data.add(new Object[]{i,((XSLFTextShape)shapes.get(i)).getText()});session.grids.add(new Grid("当前页文字","slide","",page,new String[]{"对象编号","文字"},data.toArray(new Object[0][])));session.note="可修改当前页文字；布局、图片及其他页面保持原样";
        }else throw new IOException("此格式暂不支持内置编辑");
        if(!session.revision.equals(hash(file)))throw new IOException("文件在读取时发生变化，请重新打开");return session;
    }
    public boolean dirty(){for(Grid g:grids)for(int r=0;r<g.values.length;r++)for(int c=0;c<g.columns.length;c++)if(g.editable(c)&&g.changed(r,c))return true;return false;}
    public java.awt.image.BufferedImage renderSlide(int page)throws IOException{
        try(XMLSlideShow deck=OfficeTools.loadDeck(file)){
            for(Grid grid:grids)if(grid.kind.equals("slide"))for(int r=0;r<grid.values.length;r++)if(grid.changed(r,1))OfficeTools.replaceShapeText((XSLFTextShape)deck.getSlides().get(page).getShapes().get(((Number)grid.values[r][0]).intValue()),String.valueOf(grid.values[r][1]));
            java.awt.Dimension size=deck.getPageSize();double scale=Math.min(1.5,1600d/Math.max(size.width,size.height));java.awt.image.BufferedImage image=new java.awt.image.BufferedImage((int)(size.width*scale),(int)(size.height*scale),1);java.awt.Graphics2D g=image.createGraphics();try{g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,image.getWidth(),image.getHeight());g.scale(scale,scale);PreviewFonts.apply(deck.getSlides().get(page));deck.getSlides().get(page).draw(g);}finally{g.dispose();}return image;
        }
    }
    public String serialize()throws IOException{
        ObjectMapper mapper=new ObjectMapper();ObjectNode spec=mapper.createObjectNode().put("create",false).put("expectedSha256",revision);ArrayNode ops=spec.putArray("operations");
        for(Grid g:grids)for(int r=0;r<g.values.length;r++){
            if(g.kind.equals("excel")){int first=-1,last=-1;for(int c=0;c<g.columns.length;c++)if(g.changed(r,c)){if(first<0)first=c;last=c;}if(first<0)continue;ObjectNode op=ops.addObject().put("op","cells").put("sheet",g.sheet).put("start",new org.apache.poi.ss.util.CellReference(r,first).formatAsString());ArrayNode row=op.putArray("rows").addArray();for(int c=first;c<=last;c++){Object value=g.values[r][c];if(!g.changed(r,c)){row.add(mapper.valueToTree(value));continue;}row.add(mapper.valueToTree(excelValue(value)));}}
            else if(g.kind.equals("word")&&g.changed(r,2))ops.addObject().put("op","replaceParagraph").put("index",((Number)g.values[r][0]).intValue()).put("text",String.valueOf(g.values[r][2]));
            else if(g.kind.equals("slide")&&g.changed(r,1))ops.addObject().put("op","replaceText").put("slide",g.objectIndex).put("shape",((Number)g.values[r][0]).intValue()).put("text",String.valueOf(g.values[r][1]));
            else if(g.kind.equals("table"))for(int c=0;c<g.columns.length;c++)if(g.changed(r,c)){if(g.original[r][c]==null)throw new IOException("该位置属于合并或不存在的单元格，暂不能编辑");ops.addObject().put("op","tableCell").put("table",g.objectIndex).put("row",r).put("column",c).put("text",String.valueOf(g.values[r][c]));}
        }
        if(ops.size()==0)throw new IOException("没有需要保存的修改");if(ops.size()>100)throw new IOException("本次修改超过100处，请分批保存");return mapper.writeValueAsString(spec);
    }
    private static Object excelValue(Object value){if(!(value instanceof String))return value;String text=(String)value;if(text.matches("[-+]?(?:0|[1-9]\\d*)(?:\\.\\d+)?(?:[eE][-+]?\\d+)?")){try{double n=Double.parseDouble(text);if(!Double.isInfinite(n)&&!Double.isNaN(n))return n;}catch(NumberFormatException ignored){}}return text;}
    public static String hash(File file)throws IOException{try{MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream in=Files.newInputStream(file.toPath())){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)digest.update(buffer,0,n);}StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format("%02x",b));return hex.toString();}catch(NoSuchAlgorithmException e){throw new IOException(e);}}
}
