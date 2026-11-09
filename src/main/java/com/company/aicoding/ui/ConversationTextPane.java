package com.company.aicoding.ui;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;

/** A conversation must not stretch its paragraphs to fill a tall viewport. */
final class ConversationTextPane extends JTextPane {
    double zoom = 1;
    private boolean follow=true;
    private Point saved=new Point();
    private int renderVersion;
    private JButton latest;
    void pauseFollowing(){follow=false;if(latest!=null)latest.setVisible(true);}
    void attachScroll(JScrollPane scroll,JButton button){
        QuietScrollbars.install(scroll);
        latest=button;button.setVisible(false);button.addActionListener(e->{follow=true;button.setVisible(false);scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());});
        scroll.addMouseWheelListener(e->{if(!e.isControlDown()&&e.getWheelRotation()<0)pauseFollowing();});
        scroll.getVerticalScrollBar().addAdjustmentListener(e->{if(e.getValueIsAdjusting()){
            JScrollBar bar=scroll.getVerticalScrollBar();follow=bar.getValue()+bar.getVisibleAmount()>=bar.getMaximum()-6;button.setVisible(!follow);
        }});
        scroll.getVerticalScrollBar().addMouseListener(new java.awt.event.MouseAdapter(){public void mousePressed(java.awt.event.MouseEvent e){pauseFollowing();}public void mouseReleased(java.awt.event.MouseEvent e){JScrollBar bar=scroll.getVerticalScrollBar();follow=bar.getValue()+bar.getVisibleAmount()>=bar.getMaximum()-6;button.setVisible(!follow);}});
        addKeyListener(new java.awt.event.KeyAdapter(){public void keyPressed(java.awt.event.KeyEvent e){if(e.getKeyCode()==java.awt.event.KeyEvent.VK_PAGE_UP||e.getKeyCode()==java.awt.event.KeyEvent.VK_UP||e.getKeyCode()==java.awt.event.KeyEvent.VK_HOME)pauseFollowing();}});
    }
    void beginRendering(){JViewport view=(JViewport)SwingUtilities.getAncestorOfClass(JViewport.class,this);if(view!=null)saved=view.getViewPosition();}
    ConversationTextPane() {
        setEditorKit(new StyledEditorKit() {
            public ViewFactory getViewFactory() {
                final ViewFactory standard = super.getViewFactory();
                return element -> AbstractDocument.ParagraphElementName.equals(element.getName())
                        ? new ParagraphView(element) {
                            public void paint(Graphics graphics,Shape allocation){
                                if(Boolean.TRUE.equals(getAttributes().getAttribute("userBubble"))){
                                    Rectangle r=allocation.getBounds();int left=(int)StyleConstants.getLeftIndent(getAttributes()),right=(int)StyleConstants.getRightIndent(getAttributes());
                                    Graphics g=graphics.create();try{g.setColor(new Color(226,238,254));g.fillRoundRect(r.x+Math.max(0,left-8),r.y,Math.max(0,r.width-left-right+8),r.height,16,16);}finally{g.dispose();}
                                }super.paint(graphics,allocation);
                            }
                            public float getMaximumSpan(int axis) {
                                return axis == View.Y_AXIS ? getPreferredSpan(axis) : super.getMaximumSpan(axis);
                            }
                        } : standard.create(element);
            }
        });
        ((DefaultCaret)getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
    }
    public boolean getScrollableTracksViewportWidth() { return true; }
    void finishRendering() {
        StyledDocument doc = getStyledDocument();
        java.util.Set<Component> seen=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Component,Boolean>());
        for (int offset = 0; offset < doc.getLength();) {
            Element run = doc.getCharacterElement(offset);
            AttributeSet attrs = run.getAttributes();
            int length = Math.min(doc.getLength(), run.getEndOffset()) - offset;
            Component component = StyleConstants.getComponent(attrs);
            if (component != null && seen.add(component)) scaleComponent(component);
            SimpleAttributeSet scaled = new SimpleAttributeSet();
            StyleConstants.setFontSize(scaled, Math.max(8, (int)Math.round(StyleConstants.getFontSize(attrs)*zoom)));
            // Do not rebuild ComponentViews while walking the document: a button can
            // otherwise lose its parent until the next layout pass.
            if (component == null && zoom != 1) doc.setCharacterAttributes(offset, length, scaled, false);
            offset += length;
        }
        revalidate(); repaint();
        final int version=++renderVersion;final Point position=new Point(saved);
        SwingUtilities.invokeLater(()->{
            if(version!=renderVersion)return;JViewport view=(JViewport)SwingUtilities.getAncestorOfClass(JViewport.class,this);if(view==null)return;
            int maximum=Math.max(0,getPreferredSize().height-view.getExtentSize().height);
            view.setViewPosition(new Point(0,follow?maximum:Math.min(position.y,maximum)));
        });
    }
    private void scaleComponent(Component component) {
        if(component.getFont()!=null)component.setFont(component.getFont().deriveFont((float)(component.getFont().getSize2D()*zoom)));
        if(component instanceof Container)for(Component child:((Container)component).getComponents())scaleComponent(child);
    }
}
