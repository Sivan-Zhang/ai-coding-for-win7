package com.company.aicoding.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.poi.xwpf.usermodel.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xslf.usermodel.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

/** Local snapshots and source coordinates. Never edits/deletes the user's original file. */
public final class KnowledgeLibrary {
 public static class Segment { public String location="",text=""; public Segment(){} Segment(String l,String t){location=l;text=t;} }
 public static class Document { public String id="",name="",source="",group="默认知识库",extension="";public long importedAt;public boolean enabled=true;public List<Segment> segments=new ArrayList<Segment>(); }
 public static class Citation { public String documentId="",name="",location="",excerpt="";public int number; public Citation(){} }
 private static final ObjectMapper JSON=new ObjectMapper();
 private KnowledgeLibrary(){}
 public static Path home(){return Paths.get(System.getProperty("user.home"),".ai-coding-client","knowledge");}
 public static List<File> collectImportFiles(File[] selected)throws IOException{
  Set<Path> paths=new LinkedHashSet<Path>();
  for(File entry:selected){Path path=entry.toPath();
   if(Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)){
    try(java.util.stream.Stream<Path> children=Files.walk(path)){for(Path child:(Iterable<Path>)children.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).sorted()::iterator){
     if(supportedImport(child))paths.add(child.toRealPath());
    }}
   }else if(Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))paths.add(path.toRealPath());
  }
  List<File> result=new ArrayList<File>();for(Path path:paths)result.add(path.toFile());
  if(result.isEmpty())throw new IOException("未找到支持的文档文件");return result;
 }
 private static boolean supportedImport(Path path){return path.getFileName().toString().toLowerCase(Locale.ROOT).matches(".*\\.(pdf|docx?|xlsx?|pptx?|txt|md|csv|java|html?|xml|json|log|sql|py|js|css)");}
 private static Path file(Path home,String id,String suffix)throws IOException{if(!id.matches("[a-zA-Z0-9_-]{1,80}"))throw new IOException("无效的资料编号");return home.resolve(id+suffix);}
 public static Document metadata(Path home,Path text)throws IOException{
  String name=text.getFileName().toString(),id=name.substring(0,name.length()-4);Path meta=file(home,id,".json");
  if(Files.isRegularFile(meta)){Document d=JSON.readValue(meta.toFile(),Document.class);d.id=id;return d;}
  Document d=new Document();d.id=id;d.importedAt=Files.getLastModifiedTime(text).toMillis();try(BufferedReader reader=Files.newBufferedReader(text,StandardCharsets.UTF_8)){String first=reader.readLine();d.source=first==null?name:first.replaceFirst("^来源：","");}d.name=new File(d.source).getName();return d;
 }
 public static synchronized List<Document> list(Path home)throws IOException{
  List<Document> result=new ArrayList<Document>();if(!Files.isDirectory(home))return result;
  try(java.util.stream.Stream<Path> paths=Files.list(home)){for(Path text:(Iterable<Path>)paths.filter(p->Files.isRegularFile(p)&&p.toString().endsWith(".txt"))::iterator)result.add(metadata(home,text));}
  result.sort((a,b)->Long.compare(b.importedAt,a.importedAt));return result;
 }
 public static synchronized void save(Path home,Document d)throws IOException{
  if(Files.isRegularFile(file(home,d.id,".txt"))){
   Document current=metadata(home,file(home,d.id,".txt"));
   current.name=d.name;current.group=d.group;current.enabled=d.enabled;d=current;
  }
  writeMetadata(home,d);
  KnowledgeIndex.schedule(home);
 }
 private static void writeMetadata(Path home,Document d)throws IOException{Files.createDirectories(home);Path target=file(home,d.id,".json"),temp=Files.createTempFile(home,"metadata-",".tmp");try{JSON.writeValue(temp.toFile(),d);Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}}
 public static synchronized void delete(Path home,Document d)throws IOException{
  Files.deleteIfExists(file(home,d.id,".txt"));Files.deleteIfExists(file(home,d.id,".json"));KnowledgeIndex.schedule(home);
  if(d.extension.matches("\\.[a-z0-9]{1,8}"))Files.deleteIfExists(home.resolve("originals").resolve(d.id+d.extension));
 }
 public static Path snapshot(Path home,Document d)throws IOException{if(!d.extension.matches("\\.[a-z0-9]{1,8}"))throw new IOException("旧资料未保存原件快照，请重新导入");file(home,d.id,".txt");Path p=home.resolve("originals").resolve(d.id+d.extension);if(!Files.isRegularFile(p))throw new IOException("本地快照已移除，请重新导入");return p;}
 public static Document importFile(Path home,File source,String group)throws IOException{
  if(source.length()>20L*1024*1024)throw new IOException("单份资料暂支持20MB以内");Document d=new Document();d.id=UUID.randomUUID().toString();d.name=source.getName();d.source=source.getCanonicalPath();d.importedAt=System.currentTimeMillis();d.group=group==null||group.trim().isEmpty()?"默认知识库":group.trim();int dot=d.name.lastIndexOf('.');d.extension=dot<0?"":d.name.substring(dot).toLowerCase(Locale.ROOT);
  try{writeSnapshot(home,source,d,false);}
  catch(IOException failure){
   try{delete(home,d);}catch(IOException cleanup){failure.addSuppressed(cleanup);}
   throw failure;
  }
  KnowledgeIndex.schedule(home);
  return d;
 }

 static void refreshSources(Path home) throws IOException {
  for(Document document:list(home)) {
   if(!document.enabled || !document.extension.matches("\\.[a-z0-9]{1,8}") || document.source.isEmpty())continue;
   Path source=new File(document.source).toPath();
   if(!source.isAbsolute())continue;
   java.nio.file.attribute.BasicFileAttributes attributes;
   try{attributes=Files.readAttributes(source,java.nio.file.attribute.BasicFileAttributes.class);}
   catch(NoSuchFileException missing){continue;}
   if(!attributes.isRegularFile())continue;
   Path copy=home.resolve("originals").resolve(document.id+document.extension);
   boolean hasCopy=Files.isRegularFile(copy);
   if(hasCopy && attributes.size()==Files.size(copy) && attributes.lastModifiedTime().equals(Files.getLastModifiedTime(copy)))continue;
   if(attributes.size()>20L*1024*1024)throw new IOException(document.name+" 超过 20 MB，无法更新");
   try{
    if(hasCopy && attributes.size()==Files.size(copy) && Arrays.equals(Files.readAllBytes(source),Files.readAllBytes(copy))){
     Files.setLastModifiedTime(copy,attributes.lastModifiedTime());
    }else writeSnapshot(home,source.toFile(),document,true);
   }
   catch(IOException failure){throw new IOException("无法更新《"+document.name+"》："+failure.getMessage(),failure);}
  }
 }

 private static void writeSnapshot(Path home,File source,Document document,boolean refresh)throws IOException {
  Path originals=home.resolve("originals");
  Files.createDirectories(originals);
  Path staged=Files.createTempFile(originals,"snapshot-",document.extension);
  try{
   Files.copy(source.toPath(),staged,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.COPY_ATTRIBUTES);
   String text=extract(staged.toFile(),document);
   synchronized(KnowledgeLibrary.class){
    Path body=file(home,document.id,".txt");
    if(refresh){
     if(!Files.isRegularFile(body))return;
     Document current=metadata(home,body);
     if(!current.enabled)return;
     document.name=current.name;
     document.group=current.group;
    }
    writeMetadata(home,document);
    Path stagedText=Files.createTempFile(home,"body-",".tmp");
    try{
     Files.write(stagedText,text.getBytes(StandardCharsets.UTF_8));
     Files.move(stagedText,body,StandardCopyOption.REPLACE_EXISTING);
     Files.move(staged,originals.resolve(document.id+document.extension),StandardCopyOption.REPLACE_EXISTING);
    }finally{Files.deleteIfExists(stagedText);}
   }
  }finally{Files.deleteIfExists(staged);}
 }

 private static String extract(File source,Document d)throws IOException {
  d.segments.clear();
  if(".pdf".equals(d.extension)){try(PDDocument pdf=PDDocument.load(source)){PDFTextStripper strip=new PDFTextStripper();for(int page=1;page<=pdf.getNumberOfPages();page++){strip.setStartPage(page);strip.setEndPage(page);add(d,"PDF 第"+page+"页",strip.getText(pdf));}}}
  else if(".docx".equals(d.extension)){try(InputStream in=Files.newInputStream(source.toPath());XWPFDocument word=new XWPFDocument(in)){int paragraph=0,table=0;for(IBodyElement element:word.getBodyElements()){if(element instanceof XWPFParagraph)add(d,"Word 正文第"+(++paragraph)+"段",((XWPFParagraph)element).getText());else if(element instanceof XWPFTable){table++;int row=0;for(XWPFTableRow r:((XWPFTable)element).getRows()){StringBuilder text=new StringBuilder();for(XWPFTableCell cell:r.getTableCells())text.append(cell.getText()).append(" | ");add(d,"Word 表格"+table+" 第"+(++row)+"行",text.toString());}}}}}
  else if(".xlsx".equals(d.extension)||".xls".equals(d.extension)){try(Workbook book=WorkbookFactory.create(source)){DataFormatter format=new DataFormatter();for(Sheet sheet:book)for(Row row:sheet){StringBuilder text=new StringBuilder();for(Cell cell:row)text.append(cell.getAddress().formatAsString()).append(": ").append(format.formatCellValue(cell)).append(" | ");add(d,"工作表「"+sheet.getSheetName()+"」第"+(row.getRowNum()+1)+"行",text.toString());}}}
  else if(".pptx".equals(d.extension)){try(InputStream in=Files.newInputStream(source.toPath());XMLSlideShow slides=new XMLSlideShow(in)){int page=0;for(XSLFSlide slide:slides.getSlides()){StringBuilder text=new StringBuilder();for(XSLFShape shape:slide.getShapes())if(shape instanceof XSLFTextShape)text.append(((XSLFTextShape)shape).getText()).append('\n');add(d,"幻灯片第"+(++page)+"页",text.toString());}}}
  else if(".doc".equals(d.extension)||".ppt".equals(d.extension))add(d,"转换文本（非原文页码）",com.company.aicoding.project.OfficeDocumentSupport.extractText(source,4000000));
  else if(d.extension.matches("\\.(txt|md|csv|java|html?|xml|json|log|sql|py|js|css)")){String text=readText(source);String[] lines=text.split("\\r?\\n",-1);for(int start=0;start<lines.length;start+=12){StringBuilder part=new StringBuilder();int end=Math.min(lines.length,start+12);for(int i=start;i<end;i++)part.append(lines[i]).append('\n');add(d,"原文第"+(start+1)+"—"+end+"行",part.toString());}}
  else throw new IOException("暂不支持此格式");
  if(d.segments.isEmpty())throw new IOException("未提取到正文；扫描PDF/图片暂不建立文字索引");StringBuilder text=new StringBuilder("来源："+d.source+"\n");for(Segment s:d.segments)text.append(s.text).append('\n');if(text.length()>4000000)throw new IOException("提取文本超过400万字符，请拆分资料后导入");
  return text.toString();
 }
 private static String readText(File file)throws IOException{byte[] bytes=Files.readAllBytes(file.toPath());try{return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString().replace("\ufeff","");}catch(java.nio.charset.CharacterCodingException e){return java.nio.charset.Charset.forName("GB18030").decode(java.nio.ByteBuffer.wrap(bytes)).toString();}}
 private static void add(Document d,String location,String text){if(text!=null&&!text.trim().isEmpty())d.segments.add(new Segment(location,text));}
}
