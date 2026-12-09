package com.company.aicoding.office;

import com.company.aicoding.agent.AgentAction;
import com.company.aicoding.project.ProjectPaths;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.xwpf.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xslf.usermodel.*;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.geom.Rectangle2D;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Offline Office operations. JSON batches are applied in memory and committed atomically. */
public final class OfficeTools {
    public static final String HELP = "办公工具：officeRead(paths=[文件],startLine=起始对象编号,endLine=结束编号)，返回稳定的段落/工作表/幻灯片编号；Word可query=outline获取章节索引，或query=find:关键词定位段落，再按编号读取/修改。"
        + "officeWrite(paths=[文件.docx/xlsx/pptx],query=JSON字符串)，JSON={create:true或false,operations:[...]}。create=true仅新建；修改前先officeRead。默认修改另存为智码副本，后续操作使用返回的新路径；只有用户明确要求覆盖时才指定inPlace:true，覆盖前仍备份。"
        + "可选顶层theme=blue/minimal/dark。Word操作：{op:paragraph,text:正文,heading:1}追加标题/段落；{op:replaceParagraph,index:从0起,text:新文字}；{op:table,rows:[[字符串]]}追加表格；{op:tableCell,table:从0起,row:从0起,column:从0起,text:新值}；{op:image,path:项目图片路径,width:点,height:点}追加图片。"
        + "Excel操作：{op:sheet,name:工作表名}；{op:cells,sheet:工作表名,start:A1,rows:[[字符串或数字或布尔]]}；公式字符串以=开头；{op:columnWidth,sheet:工作表名,column:从0起,width:字符数}；{op:header,sheet:表名,row:从0起}设置表头样式和冻结行。"
        + "PPT操作：{op:slide,title:标题,text:正文,layout:cover/section/content/twoColumn/metrics/timeline/bars/imageRight,rightTitle:右栏标题,rightText:右栏正文}追加页。metrics需items:[{label,value,detail}]2—4项；timeline需items:[{label,detail}]3—5项；bars需items:[{label,value:非负数}]2—6项（可编辑形状比较图，不是原生数据图表）；imageRight的image=项目内图片路径。控制密度，文字超出容量须拆页，不得编造指标。{op:replaceSlide,index:从0起,title:标题,text:正文,layout:版式}替换该页；{op:removeSlide,index:从0起}；{op:image,slide:从0起,path:项目图片路径,x:点,y:点,width:点,height:点}；"
        + "{op:textbox,slide:从0起,text:文字,x:点,y:点,width:点,height:点,size:字号,color:十六进制颜色}；{op:replaceText,slide:从0起,shape:officeRead返回的形状编号,text:新文字}。默认16:9，页面960x540点。"
        + "批量提交相关操作，分批增量写入，不要每轮重建。成功才可报告完成；officePreview(paths=[文件])打开基础预览；officeRender(paths=[文件])检测LibreOffice并转换PDF，无渲染器不影响生成。"
        + "Word基础预览不是精确分页；PPT基础渲染不包含动画；Excel仅预览已缓存公式结果，需注意尚未重算的公式。"
        + "PPT另支持{op:templateBody,index:页号,layout:正文页型,title:标题,...}在模板页添加内容区并保留外围母版；每页只用一次。支持{op:replaceImage,slide,shape,path}按原位置替换配图（此操作放批次最后，之后officeRead刷新编号）；{op:duplicateSlide,index:页编号}复制示例页到末尾；{op:tableCell,slide,shape,row,column,text}编辑表格单元格；{op:background,slide,path}把本地图片置底；{op:component,kind:metric/process/callout,slide,x,y,width,height,title,text,value,color}添加可编辑组件。编号从0起。";
    private final ObjectMapper mapper = new ObjectMapper();
    public static boolean supports(File file) { return file.getName().toLowerCase(Locale.ROOT).matches(".*\\.(docx|xlsx|pptx|pdf)$"); }
    public static boolean supportsPreview(File file){return supports(file)||file.getName().toLowerCase(Locale.ROOT).matches(".*\\.(md|markdown|html?|png|jpe?g|gif|bmp)$");}
    public static boolean isOfficeRequest(String text) { return text != null && text.matches("(?is).*((?<![a-z])(?:word|excel|ppt)(?![a-z])|docx|xlsx|pptx|幻灯片|演示文稿|电子表格|工作簿|办公文档).*" ); }
    public static File resolve(File root,String path) throws IOException {
        String safe=ProjectPaths.normalizeSafeRelativeFilePath(root.getCanonicalFile(),path);
        File file=new File(root,safe).getCanonicalFile();
        if(!file.toPath().startsWith(root.getCanonicalFile().toPath()))throw new IOException("文件不在当前项目内");
        Path walk=root.getCanonicalFile().toPath();
        for(Path part:root.getCanonicalFile().toPath().relativize(new File(root,safe).toPath())){
            String name=part.toString();if(name.equalsIgnoreCase(".git")||name.equalsIgnoreCase(".svn")||name.startsWith(".codewise-"))throw new IOException("不能直接修改内部目录");
            walk=walk.resolve(part);if(Files.isSymbolicLink(walk))throw new IOException("不能通过符号链接操作文档");
        }
        return file;
    }
    public String execute(File root,AgentAction action)throws IOException {
        if(java.util.Arrays.asList(OfficeCreationTools.NAMES).contains(action.getAction()))return new OfficeCreationTools().execute(root,action);
        if(action.getPaths().size()!=1)throw new IOException("请指定一个办公文件路径");
        File file=resolve(root,action.getPaths().get(0));
        if("officeRead".equals(action.getAction())){
            if(file.getName().toLowerCase(Locale.ROOT).endsWith(".docx")&&action.getQuery()!=null&&!action.getQuery().isEmpty())return wordIndex(file,action.getQuery(),action.getStartLine()==null?0:Math.max(0,action.getStartLine()));
            return read(file,action.getStartLine()==null?0:Math.max(0,action.getStartLine()),action.getEndLine()==null?-1:action.getEndLine());
        }
        if("officeWrite".equals(action.getAction()))return write(root,file,action.getQuery());
        if("officeRender".equals(action.getAction()))return OfficeRenderer.render(root,file);
        if("officePreview".equals(action.getAction())){if(!file.isFile()||!supportsPreview(file))throw new IOException("预览文件不存在或格式不支持");return "预览文件已就绪："+file.getName();}
        throw new IOException("未知办公工具");
    }
    public String write(File root,File file,String json)throws IOException{
        root=root.getCanonicalFile();file=file.getCanonicalFile();
        if(!file.toPath().startsWith(root.toPath()))throw new IOException("办公文件不在项目内");
        file=resolve(root,root.toPath().relativize(file.toPath()).toString());
        if(json==null||json.length()>500000)throw new IOException("操作内容为空或过长，请按章节/工作表/幻灯片分批提交");
        JsonNode spec=mapper.readTree(json),ops=spec.path("operations");
        verifyRevision(file,spec.path("expectedSha256").asText());
        if(!ops.isArray()||ops.size()==0||ops.size()>100)throw new IOException("operations须包含1—100项操作");
        boolean create=spec.path("create").asBoolean(false);
        if(!create&&!spec.path("inPlace").asBoolean(false))file=OfficeSafety.workingCopy(file);
        String theme=spec.path("theme").asText("blue"),accent=theme.equals("minimal")?"374151":theme.equals("dark")?"60A5FA":"245BBA";
        if(create&&file.exists())throw new IOException("文件已存在，请先读取，再以create=false增量修改");
        if(!create&&!file.isFile())throw new IOException("修改目标不存在，新建时请设置create=true");
        String lower=file.getName().toLowerCase(Locale.ROOT);
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        if(lower.matches(".*\\.(docx|dotx)$")){
            try(XWPFDocument doc=create?new XWPFDocument():loadDoc(file)){
                if(create)defineHeadings(doc);
                for(JsonNode op:ops){String kind=op.path("op").asText();
                    if("paragraph".equals(kind)){XWPFParagraph p=doc.createParagraph();int heading=op.path("heading").asInt(0);if(heading>0)p.setStyle("Heading"+Math.min(6,heading));XWPFRun run=p.createRun();run.setFontFamily("Microsoft YaHei");run.setFontSize(heading>0?Math.max(14,24-heading*2):11);run.setBold(heading>0);text(run,op.path("text").asText());}
                    else if("replaceParagraph".equals(kind)){int index=op.path("index").asInt(-1);if(index<0||index>=doc.getParagraphs().size())throw new IOException("段落编号不存在，请先officeRead");XWPFParagraph p=doc.getParagraphs().get(index);org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr style=p.getRuns().isEmpty()||p.getRuns().get(0).getCTR().getRPr()==null?null:(org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr)p.getRuns().get(0).getCTR().getRPr().copy();while(!p.getRuns().isEmpty())p.removeRun(0);XWPFRun run=p.createRun();if(style!=null)run.getCTR().setRPr(style);text(run,op.path("text").asText());}
                    else if("tableCell".equals(kind)){int t=op.path("table").asInt(-1),r=op.path("row").asInt(-1),c=op.path("column").asInt(-1);if(t<0||t>=doc.getTables().size()||r<0||r>=doc.getTables().get(t).getRows().size()||c<0||c>=doc.getTables().get(t).getRow(r).getTableCells().size())throw new IOException("表格单元格编号不存在");XWPFTableCell cell=doc.getTables().get(t).getRow(r).getCell(c);while(!cell.getParagraphs().isEmpty())cell.removeParagraph(0);text(cell.addParagraph().createRun(),op.path("text").asText());}
                    else if("table".equals(kind)){JsonNode rows=op.path("rows");checkRows(rows);int columns=0;for(JsonNode row:rows)columns=Math.max(columns,row.size());XWPFTable table=doc.createTable(rows.size(),columns);for(int r=0;r<rows.size();r++)for(int c=0;c<rows.get(r).size();c++){XWPFTableCell cell=table.getRow(r).getCell(c);cell.setText(rows.get(r).get(c).asText());if(r==0)cell.setColor("E8EFFB");}}
                    else if("image".equals(kind)){File image=resolve(root,op.path("path").asText());int type=imageType(image);try(InputStream in=new FileInputStream(image)){try{doc.createParagraph().createRun().addPicture(in,type,image.getName(),org.apache.poi.util.Units.toEMU(op.path("width").asDouble(400)),org.apache.poi.util.Units.toEMU(op.path("height").asDouble(240)));}catch(org.apache.poi.openxml4j.exceptions.InvalidFormatException ex){throw new IOException("图片格式不支持",ex);}}}
                    else throw new IOException("不支持的Word操作："+kind);
                }doc.write(bytes);
            }
        }else if(lower.matches(".*\\.(xlsx|xltx)$")){
            try(XSSFWorkbook book=create?new XSSFWorkbook():loadBook(file)){
                for(JsonNode op:ops){String kind=op.path("op").asText(),sheetName=op.path("sheet").asText("Sheet1");
                    if("sheet".equals(kind)){String name=op.path("name").asText("Sheet1");if(book.getSheet(name)==null)book.createSheet(name);continue;}
                    Sheet sheet=book.getSheet(sheetName);if(sheet==null)sheet=book.createSheet(sheetName);
                    if("cells".equals(kind)){JsonNode rows=op.path("rows");checkRows(rows);CellReference start=new CellReference(op.path("start").asText("A1"));int sr=start.getRow(),sc=start.getCol();if(sr<0||sc<0||sr+rows.size()>1048576)throw new IOException("单元格范围不合法");
                        for(int r=0;r<rows.size();r++){if(sc+rows.get(r).size()>16384)throw new IOException("列超出Excel范围");Row row=sheet.getRow(sr+r);if(row==null)row=sheet.createRow(sr+r);for(int c=0;c<rows.get(r).size();c++){Cell cell=row.getCell(sc+c);if(cell==null)cell=row.createCell(sc+c);JsonNode value=rows.get(r).get(c);cell.setBlank();if(value.isNull())continue;if(value.isNumber())cell.setCellValue(value.asDouble());else if(value.isBoolean())cell.setCellValue(value.asBoolean());else {String s=value.asText();if(s.startsWith("="))cell.setCellFormula(s.substring(1));else cell.setCellValue(s);}}}
                    }else if("columnWidth".equals(kind)){int col=op.path("column").asInt(-1);if(col<0||col>16383)throw new IOException("列编号不合法");sheet.setColumnWidth(col,Math.max(1,Math.min(255,op.path("width").asInt(18)))*256);}
                    else if("header".equals(kind)){int index=op.path("row").asInt(0);if(index<0||index>1048575)throw new IOException("表头行号不合法");Row row=sheet.getRow(index);if(row==null)throw new IOException("表头行不存在，请先cells写入");org.apache.poi.ss.usermodel.Font font=book.createFont();font.setBold(true);font.setColor(IndexedColors.WHITE.getIndex());CellStyle style=book.createCellStyle();style.setFont(font);style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());style.setFillPattern(FillPatternType.SOLID_FOREGROUND);style.setWrapText(true);for(Cell cell:row)cell.setCellStyle(style);row.setHeightInPoints(26);sheet.createFreezePane(0,index+1);}
                    else throw new IOException("不支持的Excel操作："+kind);
                }
                if(book.getNumberOfSheets()==0)book.createSheet("Sheet1");
                try{book.getCreationHelper().createFormulaEvaluator().evaluateAll();}catch(RuntimeException unsupported){/* Excel will recalculate unsupported formulas. */}
                book.setForceFormulaRecalculation(true);book.write(bytes);
            }
        }else if(lower.matches(".*\\.(pptx|potx)$")){
            try(XMLSlideShow deck=create?new XMLSlideShow():loadDeck(file)){
                if(create)deck.setPageSize(new Dimension(960,540));
                for(JsonNode op:ops){String kind=op.path("op").asText();
                    if("slide".equals(kind)||"replaceSlide".equals(kind)){XSLFSlide slide;
                        if("slide".equals(kind))slide=deck.createSlide();else {slide=slide(deck,op.path("index").asInt(-1));for(XSLFShape shape:new ArrayList<XSLFShape>(slide.getShapes()))slide.removeShape(shape);}
                        SlideLayouts.build(root,deck,slide,op,theme);
                    }else if("templateBody".equals(kind)){SlideLayouts.build(root,deck,slide(deck,op.path("index").asInt(-1)),op,theme,true);}else if("removeSlide".equals(kind)){int index=op.path("index").asInt(-1);slide(deck,index);deck.removeSlide(index);}
                    else if("textbox".equals(kind)){double x=op.path("x").asDouble(50),y=op.path("y").asDouble(50),w=op.path("width").asDouble(500),h=op.path("height").asDouble(120);if(x<0||y<0||w<=0||h<=0||x+w>deck.getPageSize().width||y+h>deck.getPageSize().height)throw new IOException("文本框超出幻灯片范围");addText(slide(deck,op.path("slide").asInt(-1)),op.path("text").asText(),x,y,w,h,op.path("size").asDouble(20),op.path("color").asText(defaultTextColor(slide(deck,op.path("slide").asInt(-1)))));}
                    else if("image".equals(kind)){File image=resolve(root,op.path("path").asText());int type=imageType(image);byte[] data=Files.readAllBytes(image.toPath());XSLFPictureData picture=deck.addPicture(data,type==Document.PICTURE_TYPE_PNG?org.apache.poi.sl.usermodel.PictureData.PictureType.PNG:org.apache.poi.sl.usermodel.PictureData.PictureType.JPEG);XSLFPictureShape shape=slide(deck,op.path("slide").asInt(-1)).createPicture(picture);double x=op.path("x").asDouble(60),y=op.path("y").asDouble(150),w=op.path("width").asDouble(400),h=op.path("height").asDouble(240);if(x<0||y<0||w<=0||h<=0||x+w>deck.getPageSize().width||y+h>deck.getPageSize().height)throw new IOException("图片超出幻灯片范围");shape.setAnchor(new Rectangle2D.Double(x,y,w,h));}
                    else if("replaceText".equals(kind)){XSLFSlide slide=slide(deck,op.path("slide").asInt(-1));int index=op.path("shape").asInt(-1);if(index<0||index>=slide.getShapes().size()||!(slide.getShapes().get(index) instanceof XSLFTextShape))throw new IOException("文本形状编号不合法，请officeRead定位");replaceShapeText((XSLFTextShape)slide.getShapes().get(index),op.path("text").asText());}
                    else if("duplicateSlide".equals(kind)){XSLFSlide source=slide(deck,op.path("index").asInt(-1));deck.createSlide(source.getSlideLayout()).importContent(source);}
                    else if("tableCell".equals(kind)){XSLFSlide page=slide(deck,op.path("slide").asInt(-1));int index=op.path("shape").asInt(-1),row=op.path("row").asInt(-1),column=op.path("column").asInt(-1);if(index<0||index>=page.getShapes().size()||!(page.getShapes().get(index) instanceof XSLFTable))throw new IOException("请先officeRead定位表格对象");XSLFTable table=(XSLFTable)page.getShapes().get(index);if(row<0||column<0||row>=table.getNumberOfRows()||column>=table.getNumberOfColumns())throw new IOException("表格单元格编号越界");replaceShapeText(table.getCell(row,column),op.path("text").asText());}
                    else if("background".equals(kind)){XSLFSlide page=slide(deck,op.path("slide").asInt(-1));File image=resolve(root,op.path("path").asText());imageType(image);XSLFPictureShape picture=page.createPicture(deck.addPicture(Files.readAllBytes(image.toPath()),image.getName().toLowerCase(Locale.ROOT).endsWith("png")?org.apache.poi.sl.usermodel.PictureData.PictureType.PNG:org.apache.poi.sl.usermodel.PictureData.PictureType.JPEG));picture.setAnchor(new Rectangle2D.Double(0,0,deck.getPageSize().width,deck.getPageSize().height));org.w3c.dom.Node node=picture.getXmlObject().getDomNode(),parent=node.getParentNode(),first=parent.getFirstChild();while(first!=null&&(first.getNodeType()!=org.w3c.dom.Node.ELEMENT_NODE||"nvGrpSpPr".equals(first.getLocalName())||"grpSpPr".equals(first.getLocalName())))first=first.getNextSibling();if(first!=null&&first!=node)parent.insertBefore(node,first);}
                    else if("component".equals(kind)){SlideComponents.add(slide(deck,op.path("slide").asInt(-1)),deck.getPageSize(),op);}
                    else if("replaceImage".equals(kind)){XSLFSlide page=slide(deck,op.path("slide").asInt(-1));int index=op.path("shape").asInt(-1);if(index<0||index>=page.getShapes().size()||!(page.getShapes().get(index) instanceof XSLFPictureShape))throw new IOException("请先officeRead定位图片对象");File image=resolve(root,op.path("path").asText());int type=imageType(image);XSLFPictureShape previous=(XSLFPictureShape)page.getShapes().get(index),picture=page.createPicture(deck.addPicture(Files.readAllBytes(image.toPath()),type==Document.PICTURE_TYPE_PNG?org.apache.poi.sl.usermodel.PictureData.PictureType.PNG:org.apache.poi.sl.usermodel.PictureData.PictureType.JPEG));org.openxmlformats.schemas.presentationml.x2006.main.CTPicture original=(org.openxmlformats.schemas.presentationml.x2006.main.CTPicture)previous.getXmlObject(),replacement=(org.openxmlformats.schemas.presentationml.x2006.main.CTPicture)picture.getXmlObject();original.getBlipFill().getBlip().setEmbed(replacement.getBlipFill().getBlip().getEmbed());page.getShapes().remove(picture);org.w3c.dom.Node fresh=replacement.getDomNode();fresh.getParentNode().removeChild(fresh);}
                    else throw new IOException("不支持的PPT操作："+kind);
                }deck.write(bytes);
            }
        }else throw new IOException("写入支持.docx、.xlsx、.pptx；旧版二进制格式请先转换");
        verifyRevision(file,spec.path("expectedSha256").asText());
        Files.createDirectories(file.toPath().getParent());String backup="";
        if(file.exists()){Path dir=root.toPath().resolve(".codewise-office-backups");if(Files.isSymbolicLink(dir))throw new IOException("备份目录异常");Files.createDirectories(dir);Path copy=dir.resolve(UUID.randomUUID()+"-"+file.getName());Files.copy(file.toPath(),copy);backup="；原件备份="+root.toPath().relativize(copy);}
        Path temp=Files.createTempFile(file.toPath().getParent(),".office-",".tmp");
        try{Files.write(temp,bytes.toByteArray());try{if(create)Files.move(temp,file.toPath());else Files.move(temp,file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(temp,file.toPath(),StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(temp);}
        return "办公文件已保存："+root.getCanonicalFile().toPath().relativize(file.toPath())+"；完成操作="+ops.size()+backup+"。可officeRead检查，officePreview预览。";
    }
    public String read(File file,int start,int requestedEnd)throws IOException {
        int end=requestedEnd<0?start+39:Math.min(requestedEnd,start+99);StringBuilder out=new StringBuilder();String lower=file.getName().toLowerCase(Locale.ROOT);
        if(lower.matches(".*\\.(docx|dotx)$")){try(XWPFDocument doc=loadDoc(file)){out.append("Word段落总数=").append(doc.getParagraphs().size()).append("（编号从0起）；表格总数=").append(doc.getTables().size()).append('\n');for(int i=start;i<doc.getParagraphs().size()&&i<=end;i++)out.append("paragraph ").append(i).append(" [").append(doc.getParagraphs().get(i).getStyle()).append("] ").append(doc.getParagraphs().get(i).getText()).append('\n');for(int t=0;t<doc.getTables().size();t++){out.append("table ").append(t).append('\n');for(XWPFTableRow row:doc.getTables().get(t).getRows()){for(XWPFTableCell cell:row.getTableCells())out.append(cell.getText()).append(" | ");out.append('\n');if(out.length()>16000)break;}if(out.length()>16000)break;}}}
        else if(lower.matches(".*\\.(xlsx|xltx)$")){try(XSSFWorkbook book=loadBook(file)){DataFormatter fmt=new DataFormatter();for(Sheet s:book){out.append("sheet ").append(s.getSheetName()).append("；最后行号=").append(s.getLastRowNum()).append('\n');for(int r=start;r<=end&&r<=s.getLastRowNum();r++){Row row=s.getRow(r);if(row==null)continue;for(Cell c:row){out.append(c.getAddress()).append('=').append(c.getCellType()==CellType.FORMULA?"="+c.getCellFormula():fmt.formatCellValue(c)).append(" | ");if(out.length()>16000)break;}out.append('\n');if(out.length()>16000)break;}if(out.length()>16000)break;}}}
        else if(lower.matches(".*\\.(pptx|potx)$")){try(XMLSlideShow deck=loadDeck(file)){out.append("幻灯片总数=").append(deck.getSlides().size()).append("，编号从0起\n");for(int i=start;i<=end&&i<deck.getSlides().size();i++){out.append("slide ").append(i).append('\n');int shapeIndex=0;for(XSLFShape shape:deck.getSlides().get(i).getShapes()){out.append("shape ").append(shapeIndex++).append(" ");out.append("[").append(shape.getShapeName()).append("] ");if(shape instanceof XSLFTable){XSLFTable table=(XSLFTable)shape;out.append("table ").append(table.getNumberOfRows()).append("x").append(table.getNumberOfColumns()).append("\n");for(int row=0;row<Math.min(15,table.getNumberOfRows());row++){out.append(" row ").append(row).append(": ");for(int col=0;col<Math.min(12,table.getNumberOfColumns());col++)out.append(col).append("=").append(table.getCell(row,col).getText()).append(" | ");out.append("\n");}}else if(shape instanceof XSLFTextShape)out.append(((XSLFTextShape)shape).getText());else out.append(shape.getClass().getSimpleName());out.append('\n');}if(out.length()>16000)break;}}}
        else throw new IOException("结构读取支持docx/xlsx/pptx");
        if(out.length()>16000)return out.substring(0,16000)+"\n[内容截断，请缩小对象范围，不代表完整读取]";
        return out.toString();
    }
    private String wordIndex(File file,String query,int start)throws IOException{
        boolean outline=query.equals("outline");if(!outline&&!query.startsWith("find:"))throw new IOException("Word定位query支持outline或find:关键词");String keyword=outline?"":query.substring(5);StringBuilder out=new StringBuilder("Word段落定位（编号从0起，startLine用于继续搜索；不是原文页码）\n");int count=0;
        try(XWPFDocument doc=loadDoc(file)){for(int i=start;i<doc.getParagraphs().size();i++){XWPFParagraph p=doc.getParagraphs().get(i);String text=p.getText(),style=p.getStyle();boolean match=outline?((style!=null&&style.toLowerCase(Locale.ROOT).matches("heading[1-6]"))||text.matches("^第.{1,12}[章节].*")):text.contains(keyword);if(match){out.append("paragraph ").append(i).append(" [").append(style).append("] ").append(text.substring(0,Math.min(240,text.length()))).append('\n');if(++count>=80||out.length()>12000)return out+"\nNEXT_INDEX="+(i+1);}}out.append("已检索到文档末尾；段落总数=").append(doc.getParagraphs().size());}return out.toString();
    }
    public static XWPFDocument loadDoc(File f)throws IOException{try(InputStream in=new FileInputStream(f)){return new XWPFDocument(in);}}
    public static XSSFWorkbook loadBook(File f)throws IOException{try(InputStream in=new FileInputStream(f)){return new XSSFWorkbook(in);}}
    public static XMLSlideShow loadDeck(File f)throws IOException{try(InputStream in=new FileInputStream(f)){return new XMLSlideShow(in);}}
    private static void text(XWPFRun run,String text){String[] lines=text.split("\n",-1);for(int i=0;i<lines.length;i++){if(i>0)run.addBreak();run.setText(lines[i]);}}
    private static void verifyRevision(File file,String expected)throws IOException{if(!expected.isEmpty()&&(!file.isFile()||!OfficeEditSession.hash(file).equals(expected)))throw new IOException("文件已被模型或其他程序修改，为避免覆盖，请重新加载后再编辑");}
    static void replaceShapeText(XSLFTextShape shape,String text){
        org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties style=null;
        org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraphProperties paragraphStyle=null;
        if(!shape.getTextParagraphs().isEmpty()){XSLFTextParagraph p=shape.getTextParagraphs().get(0);if(p.getXmlObject().getPPr()!=null)paragraphStyle=(org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraphProperties)p.getXmlObject().getPPr().copy();if(!p.getTextRuns().isEmpty()&&p.getTextRuns().get(0).getRPr(false)!=null)style=(org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties)p.getTextRuns().get(0).getRPr(false).copy();}
        shape.setText(text);
        for(XSLFTextParagraph p:shape.getTextParagraphs()){if(paragraphStyle!=null)p.getXmlObject().setPPr((org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraphProperties)paragraphStyle.copy());for(XSLFTextRun run:p.getTextRuns())if(style!=null)run.getRPr(true).set(style);}
    }
    static void defineHeadings(XWPFDocument doc){XWPFStyles styles=doc.createStyles();for(int i=1;i<=6;i++){org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle style=org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle.Factory.newInstance();style.setStyleId("Heading"+i);style.setType(org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType.PARAGRAPH);style.addNewName().setVal("heading "+i);style.addNewPPr().addNewOutlineLvl().setVal(java.math.BigInteger.valueOf(i-1));styles.addStyle(new XWPFStyle(style));}}
    private static int imageType(File file)throws IOException{if(!file.isFile()||file.length()>20*1024*1024)throw new IOException("图片不存在或超过20MB");String n=file.getName().toLowerCase(Locale.ROOT);if(n.endsWith(".png"))return Document.PICTURE_TYPE_PNG;if(n.endsWith(".jpg")||n.endsWith(".jpeg"))return Document.PICTURE_TYPE_JPEG;throw new IOException("图片仅支持PNG/JPEG");}
    private static void checkRows(JsonNode rows)throws IOException{if(!rows.isArray()||rows.size()==0||rows.size()>2000)throw new IOException("rows须包含1—2000行");for(JsonNode row:rows)if(!row.isArray()||row.size()==0||row.size()>200)throw new IOException("每行须包含1—200个单元格");}
    private static XSLFSlide slide(XMLSlideShow deck,int index)throws IOException{if(index<0||index>=deck.getSlides().size())throw new IOException("幻灯片编号不存在，请先officeRead");return deck.getSlides().get(index);}
    private static String defaultTextColor(XSLFSlide slide){Color color=slide.getBackground().getFillColor();if(color==null)return "243247";double brightness=(color.getRed()*299+color.getGreen()*587+color.getBlue()*114)/1000d;return brightness<145?"F0F5FB":"243247";}
    private static void addText(XSLFSlide slide,String text,double x,double y,double w,double h,double size,String color)throws IOException{if(!color.matches("[0-9a-fA-F]{6}"))throw new IOException("颜色须为6位十六进制");XSLFTextBox box=slide.createTextBox();box.setAnchor(new Rectangle2D.Double(x,y,w,h));box.setText(text);for(XSLFTextParagraph p:box.getTextParagraphs())for(XSLFTextRun r:p.getTextRuns()){r.setFontFamily("Microsoft YaHei");r.setFontSize(Math.max(8,Math.min(96,size)));r.setFontColor(Color.decode("#"+color));}}
}
