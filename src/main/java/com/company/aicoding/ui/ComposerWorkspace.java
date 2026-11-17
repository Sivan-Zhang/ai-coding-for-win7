package com.company.aicoding.ui;
import com.formdev.flatlaf.util.UIScale;
import javax.swing.*;import javax.swing.event.*;import java.awt.*;import java.awt.event.*;import java.util.function.BooleanSupplier;

/** Empty conversations are centered; active conversations keep a compact draggable input. */
final class ComposerWorkspace extends JPanel {
 private final Component timeline;private final MascotComposer composer;private final JTextArea text;private final BooleanSupplier empty;
 private final JLabel welcome=new JLabel("东安智码，数智赋能",SwingConstants.CENTER);
 private final JComponent divider=new JComponent(){protected void paintComponent(Graphics g){g.setColor(new Color(221,226,233));g.drawLine(0,getHeight()/2,getWidth(),getHeight()/2);}};
 private int manualHeight=-1,startY,startHeight;
 ComposerWorkspace(Component timeline,JPanel input,JTextArea text,BooleanSupplier empty){this.timeline=timeline;this.text=text;this.empty=empty;setLayout(null);setOpaque(true);setBackground(new Color(245,247,250));composer=new MascotComposer(input);welcome.setFont(welcome.getFont().deriveFont(Font.BOLD,UIScale.scale(28f)));welcome.setForeground(new Color(35,43,55));add(timeline);add(divider);add(composer);add(welcome);setComponentZOrder(composer,0);setComponentZOrder(divider,0);composer.attachPet(this);
  divider.setCursor(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR));MouseAdapter drag=new MouseAdapter(){public void mousePressed(MouseEvent e){startY=e.getYOnScreen();startHeight=bodyHeight();}public void mouseDragged(MouseEvent e){manualHeight=Math.max(UIScale.scale(110),Math.min(getHeight()/2,startHeight+startY-e.getYOnScreen()));revalidate();repaint();}};divider.addMouseListener(drag);divider.addMouseMotionListener(drag);
  text.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){changed();}public void removeUpdate(DocumentEvent e){changed();}public void changedUpdate(DocumentEvent e){changed();}private void changed(){manualHeight=-1;SwingUtilities.invokeLater(()->{revalidate();repaint();});}});
 }
 private int bodyHeight(){if(manualHeight>0)return manualHeight;int width=Math.max(UIScale.scale(200),text.getWidth());int lines=0;FontMetrics fm=text.getFontMetrics(text.getFont());for(String row:text.getText().split("\n",-1))lines+=Math.max(1,(fm.stringWidth(row)+width-1)/width);return Math.min(UIScale.scale(250),Math.max(UIScale.scale(120),composer.chromeHeight()+Math.max(2,lines)*fm.getHeight()));}
 public boolean isOptimizedDrawingEnabled(){return false;}
 public void doLayout(){boolean fresh=empty.getAsBoolean();if(text instanceof ConversationInputArea)((ConversationInputArea)text).setShowHint(fresh);int w=getWidth(),h=getHeight(),body=Math.min(Math.max(UIScale.scale(100),h/2),bodyHeight());int band=composer.bandHeight();welcome.setVisible(fresh);timeline.setVisible(!fresh);divider.setVisible(!fresh);int width=fresh?Math.min(w,UIScale.scale(820)):w;int x=(w-width)/2;int edge=fresh?Math.max(UIScale.scale(110),(h-body)/2+UIScale.scale(45)):h-body;composer.setBounds(x,edge-band,width,body+band);timeline.setBounds(0,0,w,Math.max(0,edge-UIScale.scale(4)));divider.setBounds(0,Math.max(0,edge-UIScale.scale(3)),w,UIScale.scale(3));welcome.setBounds(x,Math.max(0,edge-band-UIScale.scale(95)),width,UIScale.scale(50));composer.doLayout();}
 void refresh(){revalidate();repaint();}
}
