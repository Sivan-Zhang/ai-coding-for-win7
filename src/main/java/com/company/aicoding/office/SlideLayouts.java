package com.company.aicoding.office;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.poi.xslf.usermodel.*;
import org.apache.poi.sl.usermodel.ShapeType;
import java.awt.*;
import java.awt.font.*;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.text.AttributedString;
import java.io.*;

/** Layouts use a common grid, bounded text and editable native PowerPoint shapes. */
public final class SlideLayouts {
    private final XSLFSlide slide;private final double w,h;private final Color accent,ink,muted,paper,card;
    private SlideLayouts(XSLFSlide slide,Dimension size,String theme){this.slide=slide;w=size.width;h=size.height;boolean dark=theme.equals("dark");accent=Color.decode(theme.equals("minimal")?"#52655C":dark?"#70C8DB":"#2463A6");ink=Color.decode(dark?"#F0F5FB":"#1D324D");muted=Color.decode(dark?"#A6B8CB":"#64748B");paper=Color.decode(dark?"#142335":theme.equals("minimal")?"#FAF9F5":"#F7F9FC");card=Color.decode(dark?"#20354B":"#FFFFFF");}
    public static void build(File root,XMLSlideShow deck,XSLFSlide slide,JsonNode spec,String theme)throws IOException{
        build(root, deck, slide, spec, theme, false);
    }

    static void build(File root, XMLSlideShow deck, XSLFSlide slide, JsonNode spec, String theme, boolean templateBody) throws IOException {
        SlideLayouts layout = new SlideLayouts(slide, deck.getPageSize(), theme);
        try {
            if ("quote".equals(spec.path("layout").asText())) {
                layout.quote(spec, templateBody);
                return;
            }
            if (templateBody) {
                String type = spec.path("layout").asText("content");
                if ("cover".equals(type) || "section".equals(type)) throw new IOException("模板正文请用正文页型");
                int existing = slide.getShapes().size();
                layout.rect(0, 0, layout.w, layout.h, Color.WHITE, false);
                layout.draw(root, deck, spec, templateBody);
                for (XSLFShape shape : slide.getShapes().subList(existing, slide.getShapes().size())) {
                    if (!(shape instanceof XSLFSimpleShape) && !(shape instanceof XSLFGraphicFrame)) continue;
                    Rectangle2D old = shape.getAnchor();
                    Rectangle2D inset = new Rectangle2D.Double(layout.w*.045 + old.getX()*.91,
                            layout.h*.145 + old.getY()*.73, old.getWidth()*.91, old.getHeight()*.73);
                    if (shape instanceof XSLFSimpleShape) {
                        ((XSLFSimpleShape)shape).setAnchor(inset);
                        if (shape instanceof XSLFTextShape) scaleText((XSLFTextShape)shape);
                    }
                    else {
                        XSLFGraphicFrame frame = (XSLFGraphicFrame)shape;
                        frame.setAnchor(inset);
                        if (frame instanceof XSLFTable) {
                            XSLFTable table = (XSLFTable)frame;
                            for (int c = 0; c < table.getNumberOfColumns(); c++) table.setColumnWidth(c, table.getColumnWidth(c)*.91);
                            for (int r = 0; r < table.getNumberOfRows(); r++) {
                                table.setRowHeight(r, table.getRowHeight(r)*.73);
                                for (int c = 0; c < table.getNumberOfColumns(); c++) scaleText(table.getCell(r, c));
                            }
                        }
                    }
                }
            } else {
                slide.getBackground().setFillColor(layout.paper);
                layout.draw(root, deck, spec, templateBody);
            }
        } catch (IOException e) {
            throw new IOException("第 " + slide.getSlideNumber() + " 页：" + e.getMessage(), e);
        }
    }
    private void quote(JsonNode spec, boolean templateBody) throws IOException {
        String quote = spec.path("quote").asText().trim();
        if (quote.isEmpty()) throw new IOException("引文页需要 quote 正文");
        String note = spec.path("text").asText().trim();
        if (templateBody) rect(w*.045, h*.145, w*.91, h*.73, Color.WHITE, false);
        else slide.getBackground().setFillColor(paper);
        put(spec.path("title").asText(), w*.095, h*.20, w*.81, h*.10, 26, 20, ink, true);
        boolean hasNote = !note.isEmpty();
        double panelX = w*.095;
        double panelWidth = w*(hasNote ? .52 : .81);
        rect(panelX, h*.34, panelWidth, h*.44, new Color(21, 51, 82), false);
        rect(panelX, h*.34, w*.006, h*.44, new Color(78, 172, 200), false);
        put("“", panelX+w*.025, h*.36, w*.07, h*.14, 54, 32, new Color(120, 197, 219), true);
        put(quote, panelX+w*.032, h*.49, panelWidth-w*.064, h*.25, 31, 18, Color.WHITE, true);
        if (hasNote) {
            rect(w*.65, h*.39, w*.075, h*.006, accent, false);
            put(note, w*.65, h*.44, w*.25, h*.30, 18, 15, ink, false);
        }
    }

    private static void scaleText(XSLFTextShape shape) {
        for (XSLFTextParagraph paragraph : shape.getTextParagraphs()) {
            paragraph.setSpaceAfter(2d);
            for (XSLFTextRun run : paragraph.getTextRuns()) {
                Double size = run.getFontSize();
                if (size != null) run.setFontSize(size * .73);
            }
        }
    }

    private void draw(File root,XMLSlideShow deck,JsonNode spec,boolean templateBody)throws IOException{
        String type=spec.path("layout").asText("content"),title=spec.path("title").asText(),text=spec.path("text").asText();
        if(type.equals("cover")){
            rect(0,0,w,h,new Color(16,35,48),false);
            boolean illustrated = spec.hasNonNull("image");
            double width = w * (illustrated ? .46 : .86);
            put(spec.path("eyebrow").asText(),w*.07,h*.18,width,h*.08,16,13,new Color(171,226,219),true);
            double titleHeight = Math.max(66, Math.min(h*.27, height(title,width,56,true)+5));
            put(title,w*.07,h*.33,width,titleHeight,56,33,Color.WHITE,true);
            put(text,w*.07,h*.33+titleHeight+12,width,h*.14,21,15,new Color(206,222,229),false);
            rect(w*.07,h*.85,w*.86,1,new Color(83,118,128),false);
            if (illustrated) picture(deck, OfficeTools.resolve(root, spec.path("image").asText()),
                    w*.56,h*.12,w*.37,h*.67);
            return;
        }
        if(type.equals("section")){
            slide.getBackground().setFillColor(new Color(24,42,64));put(spec.path("number").asText(""),w*.06,h*.12,w*.3,h*.2,72,48,new Color(174,207,236),true);put(title,w*.06,h*.44,w*.87,h*.2,40,28,Color.WHITE,true);put(text,w*.065,h*.7,w*.85,h*.16,20,16,new Color(209,222,236),false);return;
        }
        put(title,w*.06,h*.065,w*.88,h*.14,34,25,ink,true);
        rect(w*.06,h*.225,w*.88,1,muted,false);
        if (!templateBody) put(String.format("%02d",slide.getSlideNumber()),w*.87,h*.90,w*.07,h*.075,11,10,muted,false);
        if (spec.hasNonNull("source")) put(spec.path("source").asText(),w*.06,h*.915,w*.79,h*.06,11,10,muted,false);
        if (type.equals("compose")) {
            compose(root, deck, spec.path("columns"));
            return;
        }
        if (type.equals("table")) {
            table(spec.path("rows"));
            return;
        }
        if (type.equals("cards")) {
            cards(items(spec, 2, 6));
            return;
        }
        if(type.equals("twoColumn")){
            rect(w*.055,h*.29,w*.43,h*.55,card,true);rect(w*.515,h*.29,w*.43,h*.55,card,true);
            put(spec.path("leftTitle").asText("关键发现"),w*.08,h*.33,w*.38,h*.08,21,18,accent,true);put(text,w*.08,h*.44,w*.38,h*.34,21,18,ink,false);
            put(spec.path("rightTitle").asText("下一步行动"),w*.54,h*.33,w*.38,h*.08,21,18,accent,true);put(spec.path("rightText").asText(),w*.54,h*.44,w*.38,h*.34,21,18,ink,false);return;
        }
        if(type.equals("metrics")){
            JsonNode items=items(spec,2,4);double gap=w*.025,cw=(w*.88-gap*(items.size()-1))/items.size();
            for(int i=0;i<items.size();i++){JsonNode item=items.get(i);double x=w*.06+i*(cw+gap);rect(x,h*.34,cw,h*.43,card,true);put(item.path("label").asText(),x+cw*.1,h*.39,cw*.8,h*.08,17,14,muted,false);put(item.path("value").asText(),x+cw*.1,h*.49,cw*.8,h*.13,42,26,accent,true);put(item.path("detail").asText(),x+cw*.1,h*.66,cw*.8,h*.08,15,13,ink,false);}return;
        }
        if(type.equals("timeline")){
            JsonNode items=items(spec,2,5);double cw=w*.88/items.size(),y=h*.43;rect(w*.06+20,y,w*.88-cw,2,accent,false);
            for(int i=0;i<items.size();i++){double x=w*.06+i*cw;rect(x+8,y-11,24,24,accent,true);put(String.valueOf(i+1),x+15,y-8,18,20,12,10,Color.WHITE,true);put(items.get(i).path("label").asText(),x+8,h*.52,cw-16,h*.09,19,15,ink,true);put(items.get(i).path("detail").asText(),x+8,h*.65,cw-16,h*.16,16,14,muted,false);}return;
        }
        if(type.equals("bars")){
            JsonNode items = items(spec, 2, 6);
            double max = 0;
            for (JsonNode item : items) {
                double value = item.path("value").asDouble();
                if (!item.path("value").isNumber() || !Double.isFinite(value) || value < 0) {
                    throw new IOException("条形比较图的 value 须为非负有限数值");
                }
                max = Math.max(max, value);
            }
            String unit = spec.path("unit").asText("");
            double row = h * .52 / items.size();
            for (int i = 0; i < items.size(); i++) {
                JsonNode item = items.get(i);
                double y = h * .31 + i * row;
                put(item.path("label").asText(), w*.06, y, w*.19, row*.65, 17, 14, ink, false);
                rect(w*.28, y, w*.49, row*.48, card, false);
                double value = item.path("value").asDouble();
                if (value > 0) rect(w*.28, y, w*.49*(value/max), row*.48, accent, false);
                put(item.path("value").asText() + unit, w*.79, y, w*.15, row*.65, 18, 14, ink, true);
            }
            return;
        }
        if(type.equals("imageRight")){
            put(text,w*.06,h*.31,w*.39,h*.48,23,18,ink,false);File image=OfficeTools.resolve(root,spec.path("image").asText());picture(deck,image,w*.51,h*.3,w*.43,h*.51);return;
        }
        if ("takeaway".equals(type)) {
            Color panel = new Color(21, 51, 82);
            rect(w*.06, h*.31, w*.88, h*.42, panel, false);
            rect(w*.06, h*.31, w*.008, h*.42, new Color(78, 172, 200), false);
            double textHeight = height(text, w*.75, 35, true);
            put(text, w*.105, h*.52 - Math.min(h*.16, textHeight/2), w*.75, h*.34, 35, 24, Color.WHITE, true);
            return;
        }
        if (!"content".equals(type)) throw new IOException("未知PPT版式：" + type);
        String[] lines = text.split("\n");
        double y = h*.29;
        double lineWidth = w*.80;
        if (lines.length > 6) {
            put(text, w*.065, y, lineWidth, h*.55, 24, 18, ink, false);
            return;
        }
        double font = 23;
        while (font > 18 && stackedHeight(lines, lineWidth, font) > h*.57) font--;
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            double lineHeight = height(line, lineWidth, font, false) + 4;
            rect(w*.066, y + font*.48, 6, 6, accent, true);
            put(line, w*.09, y, lineWidth, lineHeight, font, font, ink, false);
            y += lineHeight + 13;
            if (y > h*.91) throw new IOException("正文要点过长，请拆页");
        }
    }

    private static double stackedHeight(String[] lines, double width, double font) {
        double total = 0;
        for (String line : lines) {
            if (!line.trim().isEmpty()) total += height(line, width, font, false) + 17;
        }
        return total;
    }
    private void compose(File root, XMLSlideShow deck, JsonNode columns) throws IOException {
        double widths = weights(columns, "columns");
        double freeWidth = w * .88 - (columns.size() - 1) * 32;
        double x = w * .06;
        for (JsonNode column : columns) {
            double width = freeWidth * weight(column) / widths;
            JsonNode blocks = column.path("blocks");
            double heights = weights(blocks, "blocks");
            double freeHeight = h * .59 - (blocks.size() - 1) * 18;
            double y = h * .27;
            for (JsonNode block : blocks) {
                double height = freeHeight * weight(block) / heights;
                drawBlock(root, deck, block, x, y, width, height);
                y += height + 18;
            }
            x += width + 32;
        }
    }

    private static double weights(JsonNode nodes, String field) throws IOException {
        if (!nodes.isArray() || nodes.size() < 1 || nodes.size() > 3) {
            throw new IOException(field + " 需要 1–3 项");
        }
        double total = 0;
        for (JsonNode node : nodes) total += weight(node);
        return total;
    }

    private static double weight(JsonNode node) throws IOException {
        if (!node.isObject()) throw new IOException("分栏和内容块须为 JSON 对象");
        JsonNode value = node.path("weight");
        if (value.isMissingNode()) return 1;
        double weight = value.asDouble();
        if (!value.isNumber() || !Double.isFinite(weight) || weight < 1 || weight > 4) {
            throw new IOException("weight 须为 1–4 的数值");
        }
        return weight;
    }

    private void drawBlock(File root, XMLSlideShow deck, JsonNode block, double x, double y,
                           double width, double height) throws IOException {
        String kind = block.path("kind").asText("text");
        String label = block.path("label").asText();
        String text = block.path("text").asText();
        if (kind.equals("image")) {
            double caption = label.isEmpty() ? 0 : 24;
            if (height - caption < 30) throw new IOException("图片区高度不足，请调整 weight");
            picture(deck, OfficeTools.resolve(root, block.path("path").asText()), x, y, width, height - caption);
            if (caption > 0) put(label, x, y+height-20, width, 20, 13, 11, muted, false);
            return;
        }
        if (kind.equals("metric")) {
            double minimum = text.isEmpty() ? 82 : 108;
            if (height < minimum) throw new IOException("指标区高度不足，请增加该块的 weight");
            rect(x,y,width,2,accent,false);
            put(label,x,y+8,width,24,16,13,muted,false);
            put(block.path("value").asText(),x,y+33,width,49,39,24,accent,true);
            if (!text.isEmpty()) put(text,x,y+85,width,height-85,17,14,ink,false);
            return;
        }
        if (!kind.equals("text") && !kind.equals("callout")) throw new IOException("未知内容块：" + kind);
        boolean callout = kind.equals("callout");
        double inset = callout ? 16 : 0;
        double labelSpace = label.isEmpty() ? 0 : 30;
        if (height <= inset*2 + labelSpace + 16) throw new IOException("文字区高度不足，请调整 weight 或拆页");
        if (callout) rect(x,y,width,height,card,false);
        if (labelSpace > 0) put(label,x+inset,y+inset,width-inset*2,labelSpace,20,15,accent,true);
        put(text,x+inset,y+inset+labelSpace,width-inset*2,height-inset*2-labelSpace,22,15,ink,false);
    }

    private void cards(JsonNode items) throws IOException {
        int columns = items.size() == 2 || items.size() == 4 ? 2 : 3;
        int rows = (items.size() + columns - 1) / columns;
        double gap = w * .025;
        double width = (w * .88 - (columns - 1) * gap) / columns;
        double height = (h * .55 - (rows - 1) * gap) / rows;
        for (int i = 0; i < items.size(); i++) {
            JsonNode item = items.get(i);
            String label = item.path("label").asText();
            String detail = item.path("detail").asText();
            if (label.trim().isEmpty() || detail.trim().isEmpty()) {
                throw new IOException("并列卡片需要填写 label 和 detail");
            }
            double x = w * .06 + (i % columns) * (width + gap);
            double y = h * .30 + (i / columns) * (height + gap);
            rect(x, y, width, height, card, false);
            rect(x, y, 4, height, accent, false);
            put(label, x + 19, y + 14, width - 38, 33, 21, 16, accent, true);
            put(detail, x + 19, y + 54, width - 38, height - 65, 19, 15, ink, false);
        }
    }

    private void table(JsonNode rows) throws IOException {
        int columns = rows.path(0).size();
        if (!rows.isArray() || rows.size() < 2 || rows.size() > 7 || columns < 2 || columns > 5) {
            throw new IOException("表格需要 2–7 行和 2–5 列，第一行为表头");
        }
        double width = w * .88 / columns;
        double rowHeight = h * .53 / rows.size();
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            JsonNode row = rows.get(rowIndex);
            if (!row.isArray() || row.size() != columns) throw new IOException("各行列数须与表头一致");
            for (JsonNode value : row) {
                if (!(value.isTextual() || value.isNumber() || value.isBoolean())) {
                    throw new IOException("表格单元格须为文字、数值或布尔值");
                }
                if (height(value.asText(), width - 20, 15, rowIndex == 0) > rowHeight - 12) {
                    throw new IOException("表格内容超出单元格，请缩短或拆页：" + value.asText().substring(0, Math.min(24, value.asText().length())));
                }
            }
        }
        XSLFTable table = slide.createTable();
        table.setAnchor(new Rectangle2D.Double(w*.06, h*.30, width*columns, rowHeight*rows.size()));
        for (int i = 0; i < rows.size(); i++) {
            XSLFTableRow row = table.addRow();
            row.setHeight(rowHeight);
            boolean header = i == 0;
            for (JsonNode value : rows.get(i)) {
                XSLFTableCell cell = row.addCell();
                cell.setFillColor(header ? accent : i % 2 == 0 ? paper : card);
                cell.setLeftInset(10);
                cell.setRightInset(10);
                cell.setTopInset(5);
                cell.setBottomInset(5);
                cell.setText(value.asText());
                for (XSLFTextParagraph paragraph : cell.getTextParagraphs()) {
                    for (XSLFTextRun run : paragraph.getTextRuns()) {
                        run.setFontFamily("Microsoft YaHei");
                        run.setFontSize(15d);
                        run.setBold(header);
                        run.setFontColor(header && !paper.equals(Color.decode("#142335")) ? Color.WHITE : ink);
                        if (header && paper.equals(Color.decode("#142335"))) run.setFontColor(paper);
                    }
                }
            }
        }
        for (int i = 0; i < columns; i++) table.setColumnWidth(i, width);
    }
    private static JsonNode items(JsonNode spec,int min,int max)throws IOException{JsonNode items=spec.path("items");if(!items.isArray()||items.size()<min||items.size()>max)throw new IOException("此版式需要"+min+"—"+max+"个items，请提供真实内容");return items;}
    private void rect(double x,double y,double width,double height,Color color,boolean round){XSLFAutoShape shape=slide.createAutoShape();shape.setShapeType(round?ShapeType.ROUND_RECT:ShapeType.RECT);shape.setAnchor(new Rectangle2D.Double(x,y,width,height));shape.setFillColor(color);shape.setLineColor(null);}
    private void put(String text,double x,double y,double width,double height,double preferred,double min,Color color,boolean bold)throws IOException{
        double size=preferred;while(size>min&&height(text,width,size,bold)>height-2)size--;if(height(text,width,size,bold)>height-2)throw new IOException("文字超出版式容量，请缩短内容或拆页："+text.substring(0,Math.min(32,text.length())));
        XSLFTextBox box=slide.createTextBox();box.setAnchor(new Rectangle2D.Double(x,y,width,height));box.setTopInset(0);box.setBottomInset(0);box.setLeftInset(0);box.setRightInset(0);box.setText(text);for(XSLFTextParagraph p:box.getTextParagraphs()){p.setSpaceAfter(3d);for(XSLFTextRun run:p.getTextRuns()){run.setFontFamily("Microsoft YaHei");run.setFontSize(size);run.setBold(bold);run.setFontColor(color);}}
    }
    private static double height(String text,double width,double size,boolean bold){if(text.isEmpty())return 0;Font font=new Font("Microsoft YaHei",bold?Font.BOLD:Font.PLAIN,1).deriveFont((float)size);FontRenderContext context=new FontRenderContext(null,true,true);double total=0;for(String paragraph:text.split("\n",-1)){if(paragraph.isEmpty()){total+=size*1.25;continue;}AttributedString attributed=new AttributedString(paragraph);attributed.addAttribute(java.awt.font.TextAttribute.FONT,font);LineBreakMeasurer lines=new LineBreakMeasurer(attributed.getIterator(),context);while(lines.getPosition()<paragraph.length()){TextLayout line=lines.nextLayout((float)Math.max(1,width));total+=(line.getAscent()+line.getDescent()+line.getLeading())*1.1;}total+=3;}return total;}
    private void picture(XMLSlideShow deck,File image,double x,double y,double width,double height)throws IOException{
        String name=image.getName().toLowerCase(java.util.Locale.ROOT);if(!image.isFile()||image.length()>20*1024*1024||!name.matches(".*\\.(png|jpe?g)$"))throw new IOException("配图须为项目内不超过20MB的PNG/JPEG");
        try(javax.imageio.stream.ImageInputStream input=javax.imageio.ImageIO.createImageInputStream(image)){java.util.Iterator<javax.imageio.ImageReader> readers=javax.imageio.ImageIO.getImageReaders(input);if(!readers.hasNext())throw new IOException("配图不可识别");javax.imageio.ImageReader reader=readers.next();try{reader.setInput(input);double scale=Math.min(width/reader.getWidth(0),height/reader.getHeight(0)),rw=reader.getWidth(0)*scale,rh=reader.getHeight(0)*scale;XSLFPictureData data=deck.addPicture(java.nio.file.Files.readAllBytes(image.toPath()),name.endsWith(".png")?org.apache.poi.sl.usermodel.PictureData.PictureType.PNG:org.apache.poi.sl.usermodel.PictureData.PictureType.JPEG);XSLFPictureShape shape=slide.createPicture(data);shape.setAnchor(new Rectangle2D.Double(x+(width-rw)/2,y+(height-rh)/2,rw,rh));}finally{reader.dispose();}}
    }
}
