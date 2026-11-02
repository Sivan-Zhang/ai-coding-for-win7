package com.company.aicoding.ui;

import org.junit.Test;
import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import static org.junit.Assert.*;

public class ConversationTextPaneTest {
    @Test public void refreshDoesNotPullReaderToLatest()throws Exception{
        final ConversationTextPane[] pane={null};final JScrollPane[] scroll={null};final JButton[] latest={null};
        SwingUtilities.invokeAndWait(()->{
            pane[0]=new ConversationTextPane();scroll[0]=new JScrollPane(pane[0]);latest[0]=new JButton();pane[0].attachScroll(scroll[0],latest[0]);
            StringBuilder text=new StringBuilder();for(int i=0;i<200;i++)text.append("历史行 ").append(i).append('\n');
            pane[0].setText(text.toString());scroll[0].setSize(500,250);scroll[0].doLayout();scroll[0].getViewport().doLayout();pane[0].finishRendering();
        });
        SwingUtilities.invokeAndWait(()->{
            pane[0].pauseFollowing();scroll[0].getViewport().setViewPosition(new Point(0,150));pane[0].beginRendering();
            pane[0].setText(pane[0].getText()+"新输出\n");pane[0].finishRendering();
        });
        SwingUtilities.invokeAndWait(()->{assertEquals(150,scroll[0].getViewport().getViewPosition().y);assertTrue(latest[0].isVisible());latest[0].doClick();assertFalse(latest[0].isVisible());});
    }
    @Test public void paragraphsStayCompactAndZoomIsLocal() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                ConversationTextPane pane=new ConversationTextPane(),other=new ConversationTextPane();
                SimpleAttributeSet style=new SimpleAttributeSet();StyleConstants.setFontSize(style,16);
                pane.getStyledDocument().insertString(0,"第一段\n\n第二段\n\n第三段",style);
                pane.setSize(700,900);pane.finishRendering();
                int gap=pane.modelToView(5).y-pane.modelToView(0).y;
                assertTrue("Paragraph gap must not stretch to fill the viewport: "+gap,gap<90);
                pane.zoom=1.5;
                // Real rendering clears and rebuilds the document before each scale pass.
                pane.getStyledDocument().setCharacterAttributes(0,pane.getDocument().getLength(),style,true);
                pane.finishRendering();
                assertEquals(24,StyleConstants.getFontSize(pane.getStyledDocument().getCharacterElement(0).getAttributes()));
                assertEquals(1.0,other.zoom,0);
            } catch (BadLocationException e) {throw new AssertionError(e);}
        });
    }
}
