package com.company.aicoding.ui;
import com.company.aicoding.config.AppConfig;import com.company.aicoding.session.ProjectRecord;
import javax.swing.*;import java.awt.*;import java.awt.image.BufferedImage;import java.io.*;import java.nio.file.*;import javax.imageio.ImageIO;
/** Isolated real Swing layout, quick-prompt and action-preservation check. */
public final class ModernLayoutSmoke {
 public static void main(String[] args)throws Exception{
  File home=Files.createTempDirectory(new File("tmp").toPath(),"modern-layout-").toFile();System.setProperty("user.home",home.getAbsolutePath());System.setProperty("flatlaf.uiScale","1.0");
  try{SwingUtilities.invokeAndWait(()->{try{
   WorkspaceTheme.install();MainFrame host=new MainFrame(AppConfig.load(new File(home,"none.properties")));host.setSize(1440,940);host.setVisible(true);
   ConversationWorkspaceSmoke.call(host,"startConversationIn",new Class[]{ProjectRecord.class},(ProjectRecord)null);
   MainFrame code=ConversationWorkspaceSmoke.visible();host.validate();
   JButton chip=find(host,"分析当前项目架构");if(chip==null)throw new AssertionError("Empty-state chip missing");chip.doClick();
   if(!"分析当前项目架构".equals(((JTextArea)ConversationWorkspaceSmoke.field(code,"requirementArea")).getText()))throw new AssertionError("Chip did not populate composer");
   if(((JButton)ConversationWorkspaceSmoke.field(code,"restoreButton")).getParent()==null)throw new AssertionError("Restore action lost");
   ((JTextArea)ConversationWorkspaceSmoke.field(code,"requirementArea")).setText("");
   SwingUtilities.invokeLater(()->{try{host.validate();snapshot(host,new File(home,"settled.png"));}catch(Exception e){throw new RuntimeException(e);}});
   snapshot(host,new File(home,"coding.png"));
   host.setSize(1180,820);host.validate();checkModes(host);snapshot(host,new File(home,"coding-compact.png"));host.setSize(1440,940);
   ConversationWorkspaceSmoke.call(code,"switchAssistantMode",new Class[]{String.class},"office");host.validate();checkModes(host);snapshot(host,new File(home,"office.png"));
   MainFrame office=ConversationWorkspaceSmoke.visible();if(find(host,"生成工作汇报 PPT")==null)throw new AssertionError("Office chips missing");
   ConversationWorkspaceSmoke.call(office,"showDatabaseWorkspace",new Class[]{});host.validate();checkModes(host);snapshot(host,new File(home,"database.png"));
   System.out.println("PASS: quick prompts, retained restore action, three-mode capsule, compact layout; screenshots="+home);
  }catch(Exception ex){throw new RuntimeException(ex);}});Thread.sleep(600);SwingUtilities.invokeAndWait(()->{try{ConversationWorkspaceSmoke.call(ConversationWorkspaceSmoke.visible(),"switchAssistantMode",new Class[]{String.class},"office");}catch(Exception e){throw new RuntimeException(e);}});
  Thread.sleep(600);SwingUtilities.invokeAndWait(()->{try{JFrame frame=(JFrame)SwingUtilities.getWindowAncestor((Component)ConversationWorkspaceSmoke.field(ConversationWorkspaceSmoke.visible(),"requirementArea"));frame.validate();snapshot(frame,new File(home,"office-ready.png"));}catch(Exception e){throw new RuntimeException(e);}});}finally{SwingUtilities.invokeAndWait(()->{for(Frame frame:Frame.getFrames())frame.dispose();});}System.exit(0);
 }
 static int count(Container parent,String title){int n=0;for(Component c:parent.getComponents()){if(c instanceof JButton&&title.equals(((JButton)c).getText())&&c.isShowing())n++;if(c instanceof Container)n+=count((Container)c,title);}return n;}
 static JButton find(Container parent,String title){for(Component c:parent.getComponents()){if(c instanceof JButton&&title.equals(((JButton)c).getText())&&c.isShowing())return (JButton)c;if(c instanceof Container){JButton found=find((Container)c,title);if(found!=null)return found;}}return null;}
 static void checkModes(Container host){for(String title:new String[]{"智码模式","办公模式","数据库模式"}){JButton b=find(host,title);if(count(host,title)!=1||b==null||b.getWidth()<b.getPreferredSize().width)throw new AssertionError("Mode button clipped: "+title);Rectangle bounds=SwingUtilities.convertRectangle(b.getParent(),b.getBounds(),host);if(bounds.x<0||bounds.x+bounds.width>host.getWidth())throw new AssertionError("Mode outside frame");}}
 static void snapshot(JFrame frame,File file)throws Exception{BufferedImage image=new BufferedImage(frame.getWidth(),frame.getHeight(),BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();frame.paint(g);g.dispose();ImageIO.write(image,"png",file);}
}
