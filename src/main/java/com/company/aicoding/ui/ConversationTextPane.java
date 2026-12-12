package com.company.aicoding.ui;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;

/** A conversation must not stretch its paragraphs to fill a tall viewport. */
final class ConversationTextPane extends JTextPane {
    static final String USER_MESSAGE_WIDTH="userMessagePreferredWidth";
    double zoom = 1;
    private boolean resizeLayoutPending;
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
        JViewport viewport = scroll.getViewport();
        viewport.addChangeListener(new javax.swing.event.ChangeListener() {
            private Dimension viewSize = new Dimension(), extent = new Dimension();

            @Override public void stateChanged(javax.swing.event.ChangeEvent event) {
                Dimension nextSize = viewport.getViewSize(), nextExtent = viewport.getExtentSize();
                if (viewSize.equals(nextSize) && extent.equals(nextExtent)) return;
                viewSize = nextSize;
                extent = nextExtent;
                SwingUtilities.invokeLater(() -> {
                    if (follow) moveToLatest(viewport);
                });
            }
        });
        scroll.getVerticalScrollBar().addMouseListener(new java.awt.event.MouseAdapter(){public void mousePressed(java.awt.event.MouseEvent e){pauseFollowing();}public void mouseReleased(java.awt.event.MouseEvent e){JScrollBar bar=scroll.getVerticalScrollBar();follow=bar.getValue()+bar.getVisibleAmount()>=bar.getMaximum()-6;button.setVisible(!follow);}});
        addKeyListener(new java.awt.event.KeyAdapter(){public void keyPressed(java.awt.event.KeyEvent e){if(e.getKeyCode()==java.awt.event.KeyEvent.VK_PAGE_UP||e.getKeyCode()==java.awt.event.KeyEvent.VK_UP||e.getKeyCode()==java.awt.event.KeyEvent.VK_HOME)pauseFollowing();}});
    }
    void followNewMessages() {
        follow = true;
        if (latest != null) latest.setVisible(false);
    }

    private void moveToLatest(JViewport viewport) {
        int bottom = Math.max(0, viewport.getViewSize().height - viewport.getExtentSize().height);
        viewport.setViewPosition(new Point(0, bottom));
    }
    void beginRendering(){JViewport view=(JViewport)SwingUtilities.getAncestorOfClass(JViewport.class,this);if(view!=null)saved=view.getViewPosition();}
    ConversationTextPane() {
        setEditorKit(new StyledEditorKit() {
            public ViewFactory getViewFactory() {
                final ViewFactory standard = super.getViewFactory();
                return element -> AbstractDocument.ParagraphElementName.equals(element.getName())
                        ? new ParagraphView(element) {
                            public void paint(Graphics graphics,Shape allocation){
                                if (getStartOffset() < getDocument().getLength()
                                        && Boolean.TRUE.equals(getAttributes().getAttribute("userBubble"))) {
                                    Rectangle r=allocation.getBounds();int left=(int)StyleConstants.getLeftIndent(getAttributes()),right=(int)StyleConstants.getRightIndent(getAttributes());
                                    Element parent=getElement().getParentElement();int index=parent.getElementIndex(getStartOffset());Object group=getAttributes().getAttribute("userBubbleGroup");
                                    boolean previous=sameBubble(parent,index-1,group),next=sameBubble(parent,index+1,group);
                                    Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(new Color(232,238,248));int x=r.x+Math.max(0,left-8),w=Math.max(0,r.width-left-right+8),arc=16;
                                        if (Boolean.TRUE.equals(getAttributes().getAttribute("compactUserBubble"))) {
                                            int padding = com.formdev.flatlaf.util.UIScale.scale(8);
                                            x = Math.max(r.x, r.x + left - padding);
                                            int rightEdge = Math.min(r.x + r.width, r.x + r.width - right + padding);
                                            w = Math.max(0, rightEdge - x);
                                            if (!previous && !next && getViewCount() == 1) {
                                                try {
                                                    int length = Math.min(getEndOffset() - 1, getDocument().getLength()) - getStartOffset();
                                                    if (length > 0) {
                                                        String text = getDocument().getText(getStartOffset(), length);
                                                        StyledDocument doc = (StyledDocument)getDocument();
                                                        Font font = doc.getFont(doc.getCharacterElement(getStartOffset()).getAttributes());
                                                        int compactWidth = Math.min(w, g.getFontMetrics(font).stringWidth(text) + 2 * padding);
                                                        x += w - compactWidth;
                                                        w = compactWidth;
                                                    }
                                                } catch (BadLocationException ignored) {
                                                    // Keep the default width if the document offsets changed.
                                                }
                                            }
                                        }
                                        if(previous&&next)g.fillRect(x,r.y,w,r.height);
                                        else{g.fillRoundRect(x,r.y,w,r.height,arc,arc);if(previous)g.fillRect(x,r.y,w,Math.min(r.height,arc));if(next)g.fillRect(x,r.y+Math.max(0,r.height-arc),w,Math.min(r.height,arc));}
                                    }finally{g.dispose();}
                                }super.paint(graphics,allocation);
                            }
                            public float getMaximumSpan(int axis) {
                                return axis == View.Y_AXIS ? getPreferredSpan(axis) : super.getMaximumSpan(axis);
                            }
                        } : standard.create(element);
            }
        });
        ((DefaultCaret)getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        addComponentListener(new java.awt.event.ComponentAdapter(){
            public void componentResized(java.awt.event.ComponentEvent event){
                if(resizeLayoutPending)return;resizeLayoutPending=true;
                SwingUtilities.invokeLater(()->{resizeLayoutPending=false;refreshUserMessageLayout();});
            }
        });
    }
    /** Reflow existing paragraphs only: do not rebuild messages, rescale fonts or change scroll-follow state. */
    private void refreshUserMessageLayout(){
        Insets in=getInsets();float available=Math.max(0,getWidth()-in.left-in.right-com.formdev.flatlaf.util.UIScale.scale(12f));
        if(available<=0)return;
        StyledDocument document=getStyledDocument();Element root=document.getDefaultRootElement();
        for(int i=0;i<root.getElementCount();i++){
            Element paragraph=root.getElement(i);AttributeSet attrs=paragraph.getAttributes();Object value=attrs.getAttribute(USER_MESSAGE_WIDTH);
            if(!(value instanceof Number)||((Number)value).floatValue()<=0)continue;
            float indent=StyleConstants.getAlignment(attrs)==StyleConstants.ALIGN_RIGHT?0:Math.max(0,available-Math.min(available*.72f,((Number)value).floatValue()));
            if(Math.abs(StyleConstants.getLeftIndent(attrs)-indent)<.25f)continue;
            SimpleAttributeSet changed=new SimpleAttributeSet();StyleConstants.setLeftIndent(changed,indent);
            int start=paragraph.getStartOffset();document.setParagraphAttributes(start,Math.max(0,Math.min(document.getLength(),paragraph.getEndOffset())-start),changed,false);
        }
        revalidate();repaint();
    }
    private static boolean sameBubble(Element parent,int index,Object group){if(index<0||index>=parent.getElementCount())return false;AttributeSet a=parent.getElement(index).getAttributes();return Boolean.TRUE.equals(a.getAttribute("userBubble"))&&java.util.Objects.equals(group,a.getAttribute("userBubbleGroup"));}
    public boolean getScrollableTracksViewportWidth() { return true; }
    void finishRendering() {
        StyledDocument doc = getStyledDocument();
        java.util.Set<Component> seen=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Component,Boolean>());
        for (int offset = 0; offset < doc.getLength();) {
            Element run = doc.getCharacterElement(offset);
            AttributeSet attrs = run.getAttributes();
            int length = Math.min(doc.getLength(), run.getEndOffset()) - offset;
            Component component = StyleConstants.getComponent(attrs);
            Icon icon=StyleConstants.getIcon(attrs);
            if(icon instanceof MascotAssets.AvatarIcon && zoom!=1){SimpleAttributeSet resized=new SimpleAttributeSet();StyleConstants.setIcon(resized,MascotAssets.avatar((int)Math.round(icon.getIconWidth()*zoom)));doc.setCharacterAttributes(offset,length,resized,false);}

            if (component != null && seen.add(component)) scaleComponent(component);
            SimpleAttributeSet scaled = new SimpleAttributeSet();
            StyleConstants.setFontSize(scaled, Math.max(8, (int)Math.round(StyleConstants.getFontSize(attrs)*zoom)));
            // Do not rebuild ComponentViews while walking the document: a button can
            // otherwise lose its parent until the next layout pass.
            if (component == null && zoom != 1) doc.setCharacterAttributes(offset, length, scaled, false);
            offset += length;
        }
        refreshUserMessageLayout();
        revalidate(); repaint();
        final int version=++renderVersion;final Point position=new Point(saved);
        SwingUtilities.invokeLater(()->{
            if(version!=renderVersion)return;JViewport view=(JViewport)SwingUtilities.getAncestorOfClass(JViewport.class,this);if(view==null)return;
            if (follow) moveToLatest(view);
            else {
                int maximum = Math.max(0, view.getViewSize().height - view.getExtentSize().height);
                view.setViewPosition(new Point(0, Math.min(position.y, maximum)));
            }
        });
    }
    private void scaleComponent(Component component) {
        if(component.getFont()!=null)component.setFont(component.getFont().deriveFont((float)(component.getFont().getSize2D()*zoom)));
        if(component instanceof Container)for(Component child:((Container)component).getComponents())scaleComponent(child);
    }
}
