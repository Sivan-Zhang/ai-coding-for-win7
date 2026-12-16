package com.company.aicoding.ui;
import org.junit.*;import static org.junit.Assert.*;import javax.swing.*;import java.awt.*;import java.awt.image.BufferedImage;import java.util.concurrent.atomic.AtomicBoolean;
public class ComposerWorkspaceTest {
 @Test public void centersNewChatAndKeepsActiveDividerAtInputEdge()throws Exception{SwingUtilities.invokeAndWait(()->{AtomicBoolean empty=new AtomicBoolean(true);JPanel timeline=new JPanel(),input=new JPanel(new BorderLayout());JTextArea text=new JTextArea();input.add(new JScrollPane(text));input.add(new JButton("发送"),BorderLayout.SOUTH);ComposerWorkspace workspace=new ComposerWorkspace(timeline,input,text,empty::get);workspace.setSize(2500,1000);workspace.doLayout();assertFalse(timeline.isVisible());assertTrue(input.getParent().getY()>100);assertTrue(input.getParent().getX()>0);empty.set(false);workspace.doLayout();assertTrue(timeline.isVisible());assertEquals(0,input.getParent().getX());int edge=input.getParent().getY()+input.getY();assertTrue(Math.abs(timeline.getHeight()-edge)<12);int before=input.getHeight();text.setText("第一行\n第二行\n第三行\n第四行\n第五行\n第六行\n第七行\n第八行");workspace.doLayout();assertTrue(input.getHeight()>before);});}
 @Test public void blinkKeepsBodyFixedAndStartsOpen()throws Exception{BufferedImage open=MascotAssets.frame(0);for(int f=1;f<4;f++){BufferedImage frame=MascotAssets.frame(f);assertEquals(open.getWidth(),frame.getWidth());assertEquals(open.getHeight(),frame.getHeight());for(int y=0;y<open.getHeight();y++)for(int x=0;x<open.getWidth();x++)if(x<open.getWidth()*.31||x>open.getWidth()*.69||y<open.getHeight()*.24||y>open.getHeight()*.82)assertEquals(open.getRGB(x,y),frame.getRGB(x,y));}SwingUtilities.invokeAndWait(()->{try{MascotComposer composer=new MascotComposer(new JPanel(new BorderLayout()));java.lang.reflect.Method image=MascotComposer.class.getDeclaredMethod("currentImage");
 image.setAccessible(true);
 assertSame(DesktopPetAssets.PEEK,image.invoke(composer));
 }catch(Exception ex){throw new RuntimeException(ex);}});}

 private static JButton findPreset(Container parent, String name) {
  for (Component child : parent.getComponents()) {
   if (child instanceof JButton && name.equals(((JButton)child).getText())) return (JButton) child;
   if (child instanceof Container) {
    JButton found = findPreset((Container) child,name);
    if (found != null) return found;
   }
  }
  return null;
 }
 private static int pixels(JTextArea area) {
  BufferedImage image=new BufferedImage(500,150,BufferedImage.TYPE_INT_RGB);
  Graphics g=image.createGraphics();
  area.paint(g);
  g.dispose();
  return java.util.Arrays.hashCode(image.getRGB(0,0,500,150,null,0,500));
 }
 private static void hover(JButton b, boolean enter) {
  b.dispatchEvent(new java.awt.event.MouseEvent(b,enter?java.awt.event.MouseEvent.MOUSE_ENTERED:java.awt.event.MouseEvent.MOUSE_EXITED,1,0,0,0,0,false));
 }
 @Test public void previewPreservesDraftAndClickReplacesIt() throws Exception {
  SwingUtilities.invokeAndWait(()->{
   for(String[] row:new String[][]{{"office","整理会议纪要","分析Excel"},{"coding","定位报错","补充测试"},{"database","按月统计","查询样例数据"}}){
    ConversationInputArea area=new ConversationInputArea(3,60);
    JPanel input=new JPanel(new BorderLayout());
    input.add(new JScrollPane(area));
    ComposerWorkspace workspace=new ComposerWorkspace(new JPanel(),input,area,()->true);
    workspace.setWelcomeActions(()->row[0],mode->{});
    workspace.setSize(2400,1400);
    workspace.doLayout();
    area.setSize(500,150);
    JButton first=findPreset(workspace,row[1]),second=findPreset(workspace,row[2]);
    area.setText("原稿");
    area.setCaretPosition(1);
    int draft=pixels(area);
    hover(first,true);
    assertNotEquals(draft,pixels(area));
    assertEquals("原稿",area.getText());
    hover(first,false);
    assertEquals(draft,pixels(area));
    assertEquals(1,area.getCaretPosition());
    hover(first,true);
    first.doClick(0);
    hover(first,false);
    String committed=area.getText();
    assertFalse(committed.isEmpty());
    hover(second,true);
    hover(second,false);
    assertEquals(committed,area.getText());
    hover(second,true);
    second.doClick(0);
    hover(second,false);
    String replacement=area.getText();
    assertFalse(replacement.contains(committed));
    second.doClick(0);
    assertEquals(replacement,area.getText());
    hover(first,true);
    area.append("补充");
    int edited=pixels(area);
    hover(first,false);
    assertEquals(edited,pixels(area));
   }
  });
 }
}
