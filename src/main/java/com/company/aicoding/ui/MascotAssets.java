package com.company.aicoding.ui;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.concurrent.ConcurrentHashMap;

/** Shared images; no per-message image decoding or background animation threads. */
final class MascotAssets {
    private static final BufferedImage CONVERSATION_AVATAR=load("conversation-avatar.png");
    private static final BufferedImage[] FRAMES={load("blink_01.png"),load("blink_02.png"),load("blink_03.png"),load("blink_04.png"),load("blink_05.png")};
    private static final ConcurrentHashMap<Integer,AvatarIcon> ICONS=new ConcurrentHashMap<>();
    private static BufferedImage load(String name){try(InputStream in=MascotAssets.class.getResourceAsStream(name.startsWith("/") ? name : "/mascot/" + name)){if(in==null)throw new IOException("Missing mascot: "+name);BufferedImage image=ImageIO.read(in);if(image==null)throw new IOException("Invalid mascot: "+name);return image;}catch(IOException ex){throw new IllegalStateException(ex);}}
    private static final BufferedImage[] STABLE=stableFrames();
    private static BufferedImage[] stableFrames(){BufferedImage base=FRAMES[0];BufferedImage[] images=new BufferedImage[FRAMES.length];images[0]=base;for(int i=1;i<images.length;i++){BufferedImage out=new BufferedImage(base.getWidth(),base.getHeight(),BufferedImage.TYPE_INT_ARGB);out.setRGB(0,0,base.getWidth(),base.getHeight(),base.getRGB(0,0,base.getWidth(),base.getHeight(),null,0,base.getWidth()),0,base.getWidth());Graphics2D g=out.createGraphics();try{g.setClip(new Ellipse2D.Double(base.getWidth()*.32,base.getHeight()*.25,base.getWidth()*.36,base.getHeight()*.56));g.drawImage(FRAMES[i],(base.getWidth()-FRAMES[i].getWidth())/2,0,null);}finally{g.dispose();}images[i]=out;}return images;}
    private static final BufferedImage[] DISPLAY=displayFrames();
    private static BufferedImage[] displayFrames(){BufferedImage[] result=new BufferedImage[STABLE.length];for(int i=0;i<result.length;i++)result[i]=smoothOutline(STABLE[i]);return result;}
    /** Smooth only silhouette alpha; preserve opaque interior detail and extend edge RGB to avoid dark fringes. */
    static BufferedImage smoothOutline(BufferedImage source){
        int w=source.getWidth(),h=source.getHeight();BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);int[] weights={1,2,1};
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int aSum=0,rSum=0,gSum=0,bSum=0;
            for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){
                int xx=x+dx,yy=y+dy;if(xx<0||yy<0||xx>=w||yy>=h)continue;
                int pixel=source.getRGB(xx,yy),weight=weights[dx+1]*weights[dy+1],a=(pixel>>>24)*weight;
                aSum+=a;rSum+=((pixel>>>16)&255)*a;gSum+=((pixel>>>8)&255)*a;bSum+=(pixel&255)*a;
            }
            int original=source.getRGB(x,y);if(aSum==0){result.setRGB(x,y,0);continue;}int a=(aSum+8)/16;
            int rgb=aSum==4080?original&0xffffff:((rSum/aSum)<<16)|((gSum/aSum)<<8)|(bSum/aSum);
            result.setRGB(x,y,(a<<24)|rgb);
        }return result;
    }
    static BufferedImage frame(int index){return DISPLAY[Math.max(0,Math.min(DISPLAY.length-1,index))];}
    static AvatarIcon avatar(int size){return ICONS.computeIfAbsent(Math.max(12,Math.min(128,size)),AvatarIcon::new);}
    static final class AvatarIcon extends ImageIcon {
        AvatarIcon(int size){super(render(CONVERSATION_AVATAR, size));}
        private static BufferedImage render(BufferedImage source, int size) {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                double scale = Math.min(size / (double) source.getWidth(), size / (double) source.getHeight());
                int width = (int) Math.round(source.getWidth() * scale);
                int height = (int) Math.round(source.getHeight() * scale);
                graphics.drawImage(source, (size - width) / 2, (size - height) / 2, width, height, null);
            } finally {
                graphics.dispose();
            }
            return image;
        }
    }
}