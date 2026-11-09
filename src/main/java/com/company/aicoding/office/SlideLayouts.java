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
    private SlideLayouts(XSLFSlide slide,Dimension size,String theme){this.slide=slide;w=size.width;h=size.height;boolean dark=theme.equals("dark");accent=Color.decode(theme.equals("minimal")?"#52655C":dark?"#70C8DB":"#2463A6");ink=Color.decode(dark?"#F0F5FB":"#1D324D");muted=Color.decode(dark?"#A6B8CB":"#64748B");paper=Color.decode(dark?"#142335":theme.equals("minimal")?"#FAF9F5":"#F7F9FC");card=Color.decode(dark?"#20354B":"#FFFFFF");slide.getBackground().setFillColor(paper);}
    public static void build(File root,XMLSlideShow deck,XSLFSlide slide,JsonNode spec,String theme)throws IOException{
        SlideLayouts layout=new SlideLayouts(slide,deck.getPageSize(),theme);layout.draw(root,deck,spec);
    }
    private void draw(File root,XMLSlideShow deck,JsonNode spec)throws IOException{
        String type=spec.path("layout").asText("content"),title=spec.path("title").asText(),text=spec.path("text").asText();
        if(type.equals("cover")){
            rect(w*.72,0,w*.28,h,accent,false);rect(w*.06,h*.16,w*.09,5,accent,false);
            put(spec.path("eyebrow").asText("工作汇报"),w*.06,h*.08,w*.6,h*.06,14,12,muted,false);
            put(title,w*.06,h*.27,w*.61,h*.3,44,30,ink,true);put(text,w*.065,h*.64,w*.57,h*.2,19,16,muted,false);
            rect(w*.79,h*.22,w*.13,h*.13,new Color(255,255,255,35),true);rect(w*.75,h*.43,w*.2,h*.2,new Color(255,255,255,25),true);return;
        }
        if(type.equals("section")){
            slide.getBackground().setFillColor(new Color(24,42,64));put(spec.path("number").asText(""),w*.06,h*.12,w*.3,h*.2,72,48,new Color(174,207,236),true);put(title,w*.06,h*.44,w*.87,h*.2,40,28,Color.WHITE,true);put(text,w*.065,h*.7,w*.85,h*.16,20,16,new Color(209,222,236),false);return;
        }
        put(title,w*.06,h*.065,w*.88,h*.14,31,25,ink,true);rect(w*.06,h*.225,w*.075,4,accent,false);
        int index=slide.getSlideNumber();put(String.format("%02d",index),w*.88,h*.92,w*.06,h*.04,11,10,muted,false);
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
            JsonNode items=items(spec,3,5);double cw=w*.88/items.size(),y=h*.43;rect(w*.06+cw*.5,y,w*.88-cw,3,accent,false);
            for(int i=0;i<items.size();i++){double x=w*.06+i*cw;rect(x+cw*.5-12,y-11,24,24,accent,true);put(String.valueOf(i+1),x+cw*.5-5,y-8,18,20,12,10,Color.WHITE,true);put(items.get(i).path("label").asText(),x+8,h*.52,cw-16,h*.09,19,15,ink,true);put(items.get(i).path("detail").asText(),x+8,h*.65,cw-16,h*.16,16,14,muted,false);}return;
        }
        if(type.equals("bars")){
            JsonNode items=items(spec,2,6);double max=0;for(JsonNode item:items){if(!item.path("value").isNumber()||item.path("value").asDouble()<0)throw new IOException("柱状比较图的value须为非负真实数值");max=Math.max(max,item.path("value").asDouble());}max=Math.max(1,max);double row=h*.52/items.size();
            for(int i=0;i<items.size();i++){JsonNode item=items.get(i);double y=h*.31+i*row;put(item.path("label").asText(),w*.06,y,w*.19,row*.65,17,14,ink,false);rect(w*.28,y,w*.52,row*.55,card,true);rect(w*.28,y,Math.max(2,w*.52*item.path("value").asDouble()/max),row*.55,accent,true);put(item.path("value").asText(),w*.82,y,w*.12,row*.65,18,14,ink,true);}return;
        }
        if(type.equals("imageRight")){
            put(text,w*.06,h*.31,w*.39,h*.48,23,18,ink,false);File image=OfficeTools.resolve(root,spec.path("image").asText());picture(deck,image,w*.51,h*.3,w*.43,h*.51);return;
        }
        if(!type.equals("content"))throw new IOException("未知PPT版式："+type+"；可用cover/section/content/twoColumn/metrics/timeline/bars/imageRight");
        String[] lines=text.trim().isEmpty()?new String[0]:text.split("\n");
        if(lines.length>1&&lines.length<=6){double row=h*.53/lines.length;for(int i=0;i<lines.length;i++){rect(w*.06,h*.3+i*row+4,5,Math.max(18,row*.6),accent,false);put(lines[i],w*.085,h*.3+i*row,w*.82,row*.8,24,18,ink,false);}}
        else put(text,w*.065,h*.31,w*.87,h*.52,25,18,ink,false);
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
