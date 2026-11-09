package com.company.aicoding.ui;
import javax.swing.*;import java.awt.*;import java.awt.geom.*;
/** Small vector icons, independent of installed symbol fonts. */
final class SidebarIcon implements Icon {
 private final int kind;SidebarIcon(int kind){this.kind=kind;}
 public int getIconWidth(){return com.formdev.flatlaf.util.UIScale.scale(19);}public int getIconHeight(){return getIconWidth();}
 public void paintIcon(Component c,Graphics graphics,int x,int y){Graphics2D g=(Graphics2D)graphics.create();try{g.translate(x,y);g.scale(getIconWidth()/20d,getIconHeight()/20d);g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setStroke(new BasicStroke(1.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(new Color(48,77,114));if(kind==0){g.draw(new RoundRectangle2D.Double(2,2,16,13,6,6));g.drawLine(5,15,5,18);g.drawLine(10,5,10,12);g.drawLine(7,8,13,8);}else if(kind==1){Path2D p=new Path2D.Double();p.moveTo(2,6);p.lineTo(2,3);p.lineTo(8,3);p.lineTo(10,6);p.lineTo(18,6);p.lineTo(17,17);p.lineTo(2,17);p.closePath();g.draw(p);g.drawLine(6,10,14,10);}else{g.draw(new RoundRectangle2D.Double(3,2,14,16,3,3));g.drawLine(7,2,7,18);g.drawLine(10,6,14,6);g.drawLine(10,10,14,10);}}finally{g.dispose();}}
}
