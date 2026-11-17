package com.company.aicoding.ui;
import org.junit.Test;import javax.swing.*;import java.awt.*;import static org.junit.Assert.*;
public class PreviewToolbarLayoutTest {
 @Test public void controlsRemainInsideRowsAtNarrowAndWideWidths(){
  for(int width:new int[]{270,400,650,1100}){JPanel panel=new JPanel(new PreviewToolbarLayout());for(String text:new String[]{"打开…","刷新","编辑","保存修改","排版预览（PDF）","Office原生编辑","外部打开"})panel.add(new JButton(text));panel.setSize(width,1000);panel.setSize(width,panel.getPreferredSize().height);panel.doLayout();for(Component a:panel.getComponents()){assertTrue(a.getY()+a.getHeight()<=panel.getHeight());assertTrue(a.getX()+a.getWidth()<=width);for(Component b:panel.getComponents())if(a!=b)assertFalse(a.getBounds().intersects(b.getBounds()));}}
 }
 @Test public void previewHeaderShrinksAfterWidening(){OfficePreviewPanel panel=new OfficePreviewPanel(()->{});panel.setSize(300,900);panel.doLayout();Component header=((BorderLayout)panel.getLayout()).getLayoutComponent(BorderLayout.NORTH);int narrow=header.getHeight();panel.setSize(1800,900);panel.doLayout();assertTrue("header retained narrow-width blank rows",header.getHeight()<narrow);assertEquals(header.getPreferredSize().height,header.getHeight());}
}
