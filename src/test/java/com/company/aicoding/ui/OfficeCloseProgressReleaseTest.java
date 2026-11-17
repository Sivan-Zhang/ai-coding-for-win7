package com.company.aicoding.ui;
import javax.swing.*;import java.awt.*;
public class OfficeCloseProgressReleaseTest {
 static void cancel(Container parent){for(Component c:parent.getComponents()){if(c instanceof JButton&&"取消".equals(((JButton)c).getText()))((JButton)c).doClick();else if(c instanceof Container)cancel((Container)c);}}
 public static void main(String[] args)throws Exception{
  SwingUtilities.invokeAndWait(()->{
   JPanel parent=new JPanel();OfficeCloseProgress.Result success=OfficeCloseProgress.run(parent,"Test success",()->"saved");if(!success.ok)throw new AssertionError("Success lost");
   OfficeCloseProgress.Result failed=OfficeCloseProgress.run(parent,"Test error",()->{throw new java.io.IOException("test failure");});if(failed.ok||failed.error==null)throw new AssertionError("Failure hidden");
   Timer timer=new Timer(400,e->{for(Window w:Window.getWindows())if(w.isVisible()&&w instanceof JDialog&&((JDialog)w).getTitle().equals("Test cancel"))cancel((Container)w);});timer.setRepeats(false);timer.start();
   long start=System.currentTimeMillis();OfficeCloseProgress.Result cancelled=OfficeCloseProgress.run(parent,"Test cancel",()->{Thread.sleep(30000);return null;});if(!cancelled.cancelled||cancelled.ok||System.currentTimeMillis()-start>3000)throw new AssertionError("Cancel failed");
  });System.out.println("PASS: close dialog success, failure reporting, responsive cancellation");System.exit(0);
 }
}
