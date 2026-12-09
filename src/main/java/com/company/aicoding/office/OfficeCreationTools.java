package com.company.aicoding.office;
import com.company.aicoding.agent.AgentAction;import com.fasterxml.jackson.databind.*;
import org.apache.poi.xslf.usermodel.*;import org.apache.poi.xwpf.usermodel.*;import org.apache.poi.xssf.usermodel.*;
import java.io.*;import java.nio.file.*;import java.util.*;
public final class OfficeCreationTools {
 private final OfficeLibrary library;
 public OfficeCreationTools(){this(new OfficeLibrary());}
 public OfficeCreationTools(OfficeLibrary library){this.library=library;}
 public static final String[] NAMES={"officeAssets","officeTemplates","officeCreateFromTemplate","officeCom","officeRenderPages",PresentationTools.NAME};
 public static final String HELP=PresentationTools.HELP+"\n"+"officeTemplates(query={op:list}或{op:inspect,id:模板ID})列本地/内置模板并读取对象编号；officeCreateFromTemplate(paths=[新文件],query={id:模板ID或source:项目内参考文件,slides:[0,2,3],engine:auto/java/com})从原件创建副本，PPT slides可选，编号从0起；不覆盖已有文件。officeCom(query={op:environment})检测本机Office；officeCom(paths=[文件],query={op:inspect|edit,operations:[...]})通过本机Office操作，支持PPT replaceText/tableCell、Word bookmark/contentControl、Excel cells；先inspect取得对象编号。officeRenderPages(paths=[文件],startLine=起始页,endLine=结束页,query={engine:auto/com/libreoffice/java})每次最多4页，返回真实页面图供模型检查，模型不能仅凭路径声称看过图片。";
 public static String description(String name){if(name.equals(PresentationTools.NAME))return PresentationTools.HELP;if(name.equals("officeAssets"))return OfficeAssets.HELP;if(name.equals("officeTemplates"))return "列真实模板或读取结构。query为JSON字符串：{op:list}，或{op:inspect,id:模板ID}；startLine/endLine限定对象/页编号。";if(name.equals("officeCreateFromTemplate"))return "从模板创建项目内新文件，不覆盖。paths=[新文件]；query为JSON字符串{id:模板ID 或 source:项目内参考PPT路径,slides:[0,2,3],engine:auto/java/com}，slides可选且仅用于PPT，从0起，可重复。原模板不修改。公开工作汇报须传{id:public-work-report.pptx,title:封面标题,pages:[{title,layout,text/items/rows/columns}]}一次生成成品。";if(name.equals("officeRenderPages"))return "渲染真实页面图并附加到下一次模型请求，用于检查排版。paths=[文件]；startLine/endLine从0起，每次最多4页；query可为{engine:auto/com/libreoffice/java}。仅Java近似渲染时不得声称Office精确验收。";return "本机Office COM：query为JSON字符串{op:environment}检测注册；paths=[文件],query={op:inspect}读取原生对象；{op:edit,operations:[...]}实际修改。PPT:replaceText(slide,shape,text)/replaceImage(slide,shape,path，置于批次最后，后续重新inspect)/tableCell(slide,shape,row,column,text)；Word:replaceParagraph(index,text，编号按COM inspect，不与officeRead混用)/bookmark(name,text)/contentControl(tag,text)；Excel:cells(sheet,start,rows)。先inspect，不猜编号；无Office时使用Java。";}
 public String execute(File root,AgentAction action)throws IOException{String name=action.getAction();JsonNode spec=parse(action.getQuery());if(name.equals(PresentationTools.NAME))return new PresentationTools().execute(root,action,spec);if(name.equals("officeAssets"))return new OfficeAssets().execute(root,action);
  if(name.equals("officeTemplates")){if(!spec.path("op").asText("list").equals("inspect"))return new ObjectMapper().writeValueAsString(library.list());File template=library.resolve(spec.path("id").asText());return new OfficeTools().read(template,action.getStartLine()==null?0:action.getStartLine(),action.getEndLine()==null?-1:action.getEndLine());}
  if(name.equals("officeCreateFromTemplate"))return create(root,action,spec);
  if(name.equals("officeCom"))return new OfficeComBridge().execute(root,action,spec);
  if(name.equals("officeRenderPages"))return new OfficePageAudit().execute(root,action,spec);
  throw new IOException("未知办公扩展工具");
 }
 private String create(File root,AgentAction action,JsonNode spec)throws IOException{if(action.getPaths().size()!=1)throw new IOException("paths需指定一个新文件");File source=spec.hasNonNull("source")?OfficeTools.resolve(root,spec.path("source").asText()):library.resolve(spec.path("id").asText()),target=OfficeTools.resolve(root,action.getPaths().get(0));if(!source.isFile())throw new IOException("模板文件不存在，请先officeRead核对source路径");if(target.exists())throw new IOException("目标已存在，不覆盖；请officeRead后增量修改");String ext=target.getName().toLowerCase(Locale.ROOT),kind=source.getName().toLowerCase(Locale.ROOT);if(!(kind.matches(".*\\.(pptx|potx)$")&&ext.endsWith(".pptx"))&&!(kind.matches(".*\\.(docx|dotx)$")&&ext.endsWith(".docx"))&&!(kind.matches(".*\\.(xlsx|xltx)$")&&ext.endsWith(".xlsx")))throw new IOException("输出格式须与模板对应，使用pptx/docx/xlsx");if(source.length()>50L*1024*1024)throw new IOException("模板超过50MB");
  if (OfficeLibrary.PUBLIC_REPORT_ID.equals(spec.path("id").asText()) && !spec.hasNonNull("source")) {
   return createPublicReport(root, source, target, spec);
  }
  if(spec.path("engine").asText("auto").equals("com"))return new OfficeComBridge().create(root,source,target,spec);
  if(spec.path("engine").asText("auto").equals("auto")&&System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")){OfficeComBridge com=new OfficeComBridge();try{String prog=ext.endsWith("pptx")?"PowerPoint.Application":ext.endsWith("docx")?"Word.Application":"Excel.Application";if(com.environment(root).path("registered").path(prog).asBoolean())return com.create(root,source,target,spec);}catch(IOException unavailable){if(target.exists())throw unavailable;}}
  if(!Arrays.asList("auto","java").contains(spec.path("engine").asText("auto")))throw new IOException("engine需auto/java/com");
  Files.createDirectories(target.toPath().getParent());Path temp=Files.createTempFile(target.toPath().getParent(),".template-",".tmp");try{
   if(ext.endsWith(".pptx")){try(XMLSlideShow deck=OfficeTools.loadDeck(source)){deck.getPackage().replaceContentType("application/vnd.openxmlformats-officedocument.presentationml.template.main+xml","application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml");JsonNode order=spec.path("slides");if(order.isArray()){if(order.size()<1||order.size()>80)throw new IOException("slides须1—80页");int original=deck.getSlides().size();for(JsonNode i:order){if(!i.isIntegralNumber()||i.asInt()<0||i.asInt()>=original)throw new IOException("模板页号不存在");XSLFSlide page=deck.getSlides().get(i.asInt());deck.createSlide(page.getSlideLayout()).importContent(page);}for(int i=0;i<original;i++)deck.removeSlide(0);}try(OutputStream out=Files.newOutputStream(temp)){deck.write(out);}}}
   else if(ext.endsWith(".docx")){try(XWPFDocument doc=OfficeTools.loadDoc(source)){doc.getPackage().replaceContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.template.main+xml","application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml");try(OutputStream out=Files.newOutputStream(temp)){doc.write(out);}}}
   else{try(XSSFWorkbook book=OfficeTools.loadBook(source)){book.getPackage().replaceContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.template.main+xml","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml");try(OutputStream out=Files.newOutputStream(temp)){book.write(out);}}}
   Files.move(temp,target.toPath());
  }finally{Files.deleteIfExists(temp);}return "模板副本已保存："+root.getCanonicalFile().toPath().relativize(target.toPath())+"；原模板未修改；执行引擎=Java。officeRead定位对象后增量修改，保留示例页设计；占位内容必须替换。";
 }
 private String createPublicReport(File root, File source, File target, JsonNode spec) throws IOException {
  String title = spec.path("title").asText().trim();
  List<com.fasterxml.jackson.databind.node.ObjectNode> pages = PresentationPlan.prepare(spec.path("pages"), 30);
  if (title.isEmpty()) {
   throw new IOException("公开工作汇报须一次提供 title 和 1—30 页正文 pages，不能单独导出空模板。");
  }
  Files.createDirectories(target.toPath().getParent());
  Path temp = Files.createTempFile(target.toPath().getParent(), ".public-report-", ".tmp");
  try {
   try (XMLSlideShow deck = OfficeTools.loadDeck(source)) {
    List<XSLFSlide> originals = new ArrayList<>(deck.getSlides());
    XSLFSlide cover = originals.get(0);
    fillReportArtwork(cover.getShapes(), title, spec.path("department").asText(), spec.path("date").asText(), true);
    int index = 0;
    int[] bodyPages = {2, 3, 5, 7, 8};
    for (JsonNode slideSpec : pages) {
     XSLFSlide reference = originals.get(bodyPages[index++ % bodyPages.length]);
     XSLFSlide body = deck.createSlide(reference.getSlideLayout()).importContent(reference);
     fillReportArtwork(body.getShapes(), "", "", "", false);
     SlideLayouts.build(root, deck, body, slideSpec, "blue", true);
    }
    XSLFSlide closing = originals.get(9);
    deck.setSlideOrder(closing, deck.getSlides().size() - 1);
    for (int i = 8; i >= 1; i--) deck.removeSlide(i);
    try (OutputStream out = Files.newOutputStream(temp)) { deck.write(out); }
   }
   Files.move(temp, target.toPath());
  } finally {
   Files.deleteIfExists(temp);
  }
  return "办公文件已保存：" + root.getCanonicalFile().toPath().relativize(target.toPath())
          + "；正文 " + pages.size() + " 页。请用 officeRenderPages 检查成品。";
 }

 private void fillReportArtwork(List<XSLFShape> shapes, String title, String department, String date, boolean cover) {
  for (XSLFShape shape : shapes) {
   if (shape instanceof XSLFGroupShape) {
    fillReportArtwork(((XSLFGroupShape)shape).getShapes(), title, department, date, cover);
   } else if (shape instanceof XSLFTextShape) {
    XSLFTextShape box = (XSLFTextShape)shape;
    for (XSLFTextParagraph paragraph : box.getTextParagraphs()) {
     for (XSLFTextRun run : paragraph.getTextRuns()) {
      String text = run.getRawText().trim();
      if (text.matches("X{4,}")) {
       run.setText(cover && text.length() == 13 ? title : cover ? department : "");
      } else if ("XXXX.XX".equals(text)) {
       run.setText(date);
      } else if (cover && ("密级".equals(text) || "部门".equals(text) || "日期".equals(text))) {
       if ("密级".equals(text) || ("部门".equals(text) && department.isEmpty())
               || ("日期".equals(text) && date.isEmpty())) run.setText("");
      } else if (!cover && (text.matches("第[一二三]部分") || text.replace(" ", "").equals("目录"))) {
       run.setText("");
      }
     }
    }
   }
  }
 }

 static JsonNode parse(String text)throws IOException{JsonNode value=new ObjectMapper().readTree(text==null||text.trim().isEmpty()?"{}":text);if(value==null||!value.isObject())throw new IOException("query需JSON对象");return value;}
 public static boolean requiresApproval(AgentAction action)throws IOException{String name=action.getAction();if(name.equals(PresentationTools.NAME))return !parse(action.getQuery()).path("op").asText().equals("check");if(name.equals("officeWrite")||name.equals("officeCreateFromTemplate")||name.equals("officeRender")||name.equals("officeRenderPages"))return true;if(name.equals("officeAssets"))return !parse(action.getQuery()).path("op").asText("list").equals("list");if(name.equals("officeCom"))return !parse(action.getQuery()).path("op").asText("environment").equals("environment");return false;}
}
