package com.company.aicoding.ui;

import javax.swing.*;
import java.awt.*;

/** Bounded selectable text, including long encoded commands and large UI scaling. */
public final class OperationConfirmDialog {
    private OperationConfirmDialog(){}
    public static boolean show(Component owner,String title,String detail){
        JTextArea text=new JTextArea(detail==null?"":detail);
        text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(false);text.setCaretPosition(0);
        text.setFont(UIManager.getFont("TextArea.font"));text.setMargin(new Insets(10,10,10,10));
        JScrollPane scroll=new JScrollPane(text);scroll.setMinimumSize(new Dimension(120,80));
        GraphicsConfiguration gc=owner==null?null:owner.getGraphicsConfiguration();
        Rectangle screen=gc==null?GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds():gc.getBounds();
        if(gc!=null){Insets insets=Toolkit.getDefaultToolkit().getScreenInsets(gc);screen=new Rectangle(screen.x+insets.left,screen.y+insets.top,screen.width-insets.left-insets.right,screen.height-insets.top-insets.bottom);}
        scroll.setPreferredSize(new Dimension(Math.min(760,Math.max(160,screen.width-140)),Math.min(360,Math.max(100,screen.height/2))));
        JOptionPane pane=new JOptionPane(scroll,JOptionPane.QUESTION_MESSAGE,JOptionPane.YES_NO_OPTION);
        JDialog dialog=pane.createDialog(owner,title);dialog.setResizable(true);
        dialog.setSize(Math.min(dialog.getWidth(),screen.width),Math.min(dialog.getHeight(),screen.height));
        dialog.setLocation(screen.x+(screen.width-dialog.getWidth())/2,screen.y+(screen.height-dialog.getHeight())/2);
        dialog.setVisible(true);dialog.dispose();Object value=pane.getValue();return value instanceof Integer&&((Integer)value)==JOptionPane.YES_OPTION;
    }
}
