package com.company.aicoding.ui;
import javax.swing.*;import javax.swing.plaf.basic.BasicScrollBarUI;import java.awt.*;import java.awt.event.*;
/** Keep a stable narrow gutter; paint the thumb only while scrolling or interacting. */
final class QuietScrollbars {
 private QuietScrollbars(){}
 static void install(JScrollPane pane){JScrollBar bar=pane.getVerticalScrollBar();bar.setPreferredSize(new Dimension(com.formdev.flatlaf.util.UIScale.scale(7),0));bar.setOpaque(false);bar.setUI(new QuietUI(pane));}
 private static final class QuietUI extends BasicScrollBarUI {
  final JScrollPane pane;boolean visible;int previous;final Timer idle=new Timer(1100,e->hide());
  final MouseWheelListener wheel=e->show();final AdjustmentListener adjustment=e->{if(e.getValue()!=previous){previous=e.getValue();show();}};
  final MouseAdapter mouse=new MouseAdapter(){public void mouseEntered(MouseEvent e){show();}public void mousePressed(MouseEvent e){show();}public void mouseReleased(MouseEvent e){idle.restart();}};
  QuietUI(JScrollPane pane){this.pane=pane;idle.setRepeats(false);}
  private void show(){visible=true;if(scrollbar!=null){scrollbar.repaint();idle.restart();}}
  private void hide(){if(scrollbar!=null&&scrollbar.getValueIsAdjusting()){idle.restart();return;}visible=false;if(scrollbar!=null)scrollbar.repaint();}
  protected void installListeners(){super.installListeners();previous=scrollbar.getValue();pane.addMouseWheelListener(wheel);scrollbar.addAdjustmentListener(adjustment);scrollbar.addMouseListener(mouse);}
  protected void uninstallListeners(){idle.stop();pane.removeMouseWheelListener(wheel);scrollbar.removeAdjustmentListener(adjustment);scrollbar.removeMouseListener(mouse);super.uninstallListeners();}
  protected JButton createDecreaseButton(int direction){return zero();}protected JButton createIncreaseButton(int direction){return zero();}
  private JButton zero(){JButton button=new JButton();button.setPreferredSize(new Dimension());button.setMinimumSize(new Dimension());button.setMaximumSize(new Dimension());return button;}
  protected Dimension getMinimumThumbSize(){return new Dimension(com.formdev.flatlaf.util.UIScale.scale(7),com.formdev.flatlaf.util.UIScale.scale(28));}
  protected void paintTrack(Graphics g,JComponent c,Rectangle r){}
  protected void paintThumb(Graphics graphics,JComponent c,Rectangle r){if(!visible||!c.isEnabled()||r.isEmpty())return;Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(new Color(132,151,175));g.fillRoundRect(r.x+1,r.y,Math.max(2,r.width-2),r.height,r.width,r.width);}finally{g.dispose();}}
 }
}
