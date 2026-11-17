package com.company.aicoding.ui;
import javax.imageio.ImageIO;import java.awt.*;import java.awt.image.BufferedImage;import java.io.*;
/** User-provided 512px offline animation frames; each sequence uses one shared crop. */
final class DesktopPetAssets {
 // Calibration is in source pixels: land_04's round body is the reference, not its wing span.
 private static final double REFERENCE_BODY_WIDTH=224,REFERENCE_CENTER_X=254,REFERENCE_CENTER_Y=293;
 private static final BufferedImage[] RAW_BLINK=sequence("02_Blink/blink_",5);
 private static final BufferedImage HAPPY_CLOSED=load("02_Blink/happy_closed.png");
 static final BufferedImage[] LAND=sequence("04_Landing/land_",4);
 static final Rectangle REFERENCE_BOUNDS=bounds(LAND[LAND.length-1]);
 static final Rectangle PEEK_EYE_BOUNDS=new Rectangle(184,214,140,140);
 static final BufferedImage[] PEEK_BLINK=calibratedPeek();
 static final BufferedImage PEEK=PEEK_BLINK[0];
 static final BufferedImage[] DRAG=calibratedDrag(),IDLE=restingFrames(LAND[LAND.length-1]);
 static final BufferedImage[] BLINK=blinkFor(IDLE[0],183,218);
 static final Rectangle PEEK_BOUNDS=bounds(PEEK),BODY_BOUNDS=bodyBounds();
 private static BufferedImage calibrate(BufferedImage source,double bodyWidth,double centerX,double centerY){
  double scale=REFERENCE_BODY_WIDTH/bodyWidth;BufferedImage out=new BufferedImage(512,512,BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D g=out.createGraphics();
  try{g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);g.translate(REFERENCE_CENTER_X-centerX*scale,REFERENCE_CENTER_Y-centerY*scale);g.scale(scale,scale);g.drawImage(source,0,0,null);}finally{g.dispose();}return out;
 }
 private static BufferedImage[] calibratedPeek(){
  BufferedImage strip=load("02_Blink/peek_blink_strip.png");double ratio=strip.getWidth()/1619d;int[] cuts={0,338,653,967,1282,1619};double[] centers={178,494,811,1126,1440};BufferedImage[] frames=new BufferedImage[5];
  for(int i=0;i<5;i++){int left=(int)Math.round(cuts[i]*ratio),right=(int)Math.round(cuts[i+1]*ratio);BufferedImage cell=mainSilhouette(strip.getSubimage(left,0,right-left,strip.getHeight()));frames[i]=calibrate(cell,180*ratio,centers[i]*ratio-left,486*strip.getHeight()/971d);}
  // Keep the new perched body's outline steady; use the supplied sequence's eye region only.
  BufferedImage base=frames[0];Rectangle eye=PEEK_EYE_BOUNDS;for(int i=1;i<4;i++){BufferedImage out=new BufferedImage(512,512,BufferedImage.TYPE_INT_ARGB_PRE),patch=new BufferedImage(eye.width,eye.height,BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D p=patch.createGraphics();try{p.drawImage(frames[i],0,0,eye.width,eye.height,eye.x,eye.y,eye.x+eye.width,eye.y+eye.height,null);p.setComposite(AlphaComposite.DstIn);p.setPaint(new RadialGradientPaint(eye.width/2f,eye.height/2f,eye.width/2f,new float[]{0,.8f,1},new Color[]{Color.WHITE,Color.WHITE,new Color(255,255,255,0)}));p.fillRect(0,0,eye.width,eye.height);}finally{p.dispose();}Graphics2D g=out.createGraphics();try{g.drawImage(base,0,0,null);g.drawImage(patch,eye.x,eye.y,null);}finally{g.dispose();}frames[i]=out;}frames[4]=base;return frames;
 }
 private static BufferedImage[] calibratedDrag(){
  BufferedImage strip=load("03_Drag/drag_strip.png");if(strip.getWidth()%3!=0)throw new IllegalStateException("拖拽合图必须包含三个等宽画格");
  int width=strip.getWidth()/3;BufferedImage[] frames=new BufferedImage[3];
  // Calibrated against land_04's body size and eye anchor. Rotation remains in the supplied artwork.
  double[][] centers={{370.9,323.7},{322.4,329.7},{378.4,327.2}};
  for(int i=0;i<3;i++)frames[i]=calibrate(mainSilhouette(strip.getSubimage(i*width,0,width,strip.getHeight())),324,centers[i][0],centers[i][1]);return frames;
 }
 /** Remove detached export speckles while retaining soft transparency next to the main silhouette. */
 private static BufferedImage mainSilhouette(BufferedImage source){
  int w=source.getWidth(),h=source.getHeight(),n=w*h;int[] pixels=source.getRGB(0,0,w,h,null,0,w),labels=new int[n],queue=new int[n];int id=0,best=0,bestSize=0;
  for(int start=0;start<n;start++)if(labels[start]==0&&(pixels[start]>>>24)>24){
   int head=0,tail=0;id++;queue[tail++]=start;labels[start]=id;
   while(head<tail){int current=queue[head++],x=current%w,y=current/w;for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int xx=x+dx,yy=y+dy;if(xx<0||xx>=w||yy<0||yy>=h)continue;int next=yy*w+xx;if(labels[next]==0&&(pixels[next]>>>24)>24){labels[next]=id;queue[tail++]=next;}}}
   if(tail>bestSize){best=id;bestSize=tail;}
  }
  if(bestSize==0)throw new IllegalStateException("拖拽画格没有可见角色");
  int[] clean=new int[n];for(int i=0;i<n;i++){boolean keep=labels[i]==best;if(!keep&&(pixels[i]>>>24)>0){int x=i%w,y=i/w;for(int dy=-2;dy<=2&&!keep;dy++)for(int dx=-2;dx<=2;dx++){int xx=x+dx,yy=y+dy;if(xx>=0&&xx<w&&yy>=0&&yy<h&&labels[yy*w+xx]==best){keep=true;break;}}}if(keep)clean[i]=pixels[i];}
  BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);result.setRGB(0,0,w,h,clean,0,w);return result;
 }
 private static BufferedImage load(String name){try(InputStream in=DesktopPetAssets.class.getResourceAsStream("/mascot/pet/"+name)){if(in==null)throw new IOException(name);BufferedImage image=ImageIO.read(in);if(image==null)throw new IOException(name);return MascotAssets.smoothOutline(image);}catch(IOException e){throw new IllegalStateException("吉祥物素材读取失败："+name,e);}}
 private static BufferedImage[] sequence(String prefix,int count){BufferedImage[] frames=new BufferedImage[count];for(int i=0;i<count;i++)frames[i]=load(prefix+String.format(java.util.Locale.ROOT,"%02d",i+1)+".png");return frames;}
 private static Rectangle bounds(BufferedImage image){int minX=image.getWidth(),minY=image.getHeight(),maxX=-1,maxY=-1;for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)if((image.getRGB(x,y)>>>24)>12){minX=Math.min(minX,x);minY=Math.min(minY,y);maxX=Math.max(maxX,x);maxY=Math.max(maxY,y);}return maxX<0?new Rectangle(0,0,image.getWidth(),image.getHeight()):new Rectangle(Math.max(0,minX-2),Math.max(0,minY-2),Math.min(image.getWidth()-Math.max(0,minX-2),maxX-minX+5),Math.min(image.getHeight()-Math.max(0,minY-2),maxY-minY+5));}
 private static Rectangle bodyBounds(){Rectangle r=null;for(BufferedImage[] group:new BufferedImage[][]{BLINK,DRAG,LAND,IDLE})for(BufferedImage image:group)r=r==null?bounds(image):r.union(bounds(image));return r;}
 /** Stay on the final landing pose; breathing must never swap to a different character drawing. */
 private static BufferedImage[] restingFrames(BufferedImage base){
  BufferedImage[] frames=new BufferedImage[4];frames[0]=frames[2]=base;Rectangle r=bounds(base);double floor=r.y+r.height-2;
  for(int i:new int[]{1,3}){double scale=i==1?.996:1.004;BufferedImage image=new BufferedImage(512,512,BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D g=image.createGraphics();try{g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.translate(0,floor*(1-scale));g.scale(1,scale);g.drawImage(base,0,0,null);}finally{g.dispose();}frames[i]=image;}return frames;
 }
 /** Change the eye only. The source reference has rough outer transparency, which is never used. */
 private static BufferedImage[] blinkFor(BufferedImage base,int x,int y){
  BufferedImage[] frames=new BufferedImage[5];frames[0]=frames[4]=base;
  for(int i=1;i<4;i++){
   BufferedImage result=new BufferedImage(512,512,BufferedImage.TYPE_INT_ARGB_PRE),patch=new BufferedImage(136,136,BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D p=patch.createGraphics();
   try{p.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    if(i==2)p.drawImage(HAPPY_CLOSED,0,0,136,136,455,462,807,814,null);
    else p.drawImage(RAW_BLINK[i],0,0,136,136,187,197,323,333,null);
    p.setComposite(AlphaComposite.DstIn);p.setPaint(new RadialGradientPaint(68,68,68,new float[]{0,.75f,1},new Color[]{Color.WHITE,Color.WHITE,new Color(255,255,255,0)}));p.fillRect(0,0,136,136);
   }finally{p.dispose();}
   Graphics2D g=result.createGraphics();try{g.drawImage(base,0,0,null);g.drawImage(patch,x,y,null);}finally{g.dispose();}frames[i]=result;
  }return frames;
 }
 private DesktopPetAssets(){}
}
