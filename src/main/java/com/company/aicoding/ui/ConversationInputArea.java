package com.company.aicoding.ui;
import javax.swing.*;import java.awt.*;
final class ConversationInputArea extends JTextArea {
 private boolean showHint=true;
 void setShowHint(boolean value){if(showHint!=value){showHint=value;repaint();}}
 ConversationInputArea(int rows,int columns){super(rows,columns);}
 protected void paintComponent(Graphics graphics){super.paintComponent(graphics);if(showHint&&getDocument().getLength()==0){Graphics2D g=(Graphics2D)graphics.create();try{g.setFont(getFont());g.setColor(new Color(143,150,160));Insets in=getInsets();g.drawString("今天想完成什么？粘贴图片或拖入文件开始。",in.left+3,in.top+g.getFontMetrics().getAscent()+2);}finally{g.dispose();}}}
}
