package com.company.aicoding.ui;
import org.junit.Test;import javax.swing.*;import java.awt.*;import java.awt.event.*;import java.lang.reflect.*;import static org.junit.Assert.*;
public class QuietScrollbarsTest {
 private boolean visible(JScrollBar bar)throws Exception{Field f=bar.getUI().getClass().getDeclaredField("visible");f.setAccessible(true);return f.getBoolean(bar.getUI());}
 @Test public void thumbShowsDuringScrollAndHidesWithoutChangingGutterWidth()throws Exception{
  JScrollPane[] pane={null};int[] width={0};SwingUtilities.invokeAndWait(()->{JTextArea text=new JTextArea();for(int i=0;i<200;i++)text.append("line "+i+"\n");pane[0]=new JScrollPane(text);QuietScrollbars.install(pane[0]);pane[0].setSize(350,200);pane[0].doLayout();width[0]=pane[0].getVerticalScrollBar().getWidth();pane[0].dispatchEvent(new MouseWheelEvent(pane[0],MouseEvent.MOUSE_WHEEL,System.currentTimeMillis(),0,50,50,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,3,1));});
  SwingUtilities.invokeAndWait(()->{try{assertTrue(visible(pane[0].getVerticalScrollBar()));}catch(Exception ex){throw new RuntimeException(ex);}});Thread.sleep(1500);
  SwingUtilities.invokeAndWait(()->{try{assertFalse(visible(pane[0].getVerticalScrollBar()));assertEquals(width[0],pane[0].getVerticalScrollBar().getWidth());pane[0].getVerticalScrollBar().setUI(new javax.swing.plaf.basic.BasicScrollBarUI());}catch(Exception ex){throw new RuntimeException(ex);}});
 }
}
