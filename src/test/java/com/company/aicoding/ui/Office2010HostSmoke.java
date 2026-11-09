package com.company.aicoding.ui;
import javax.swing.*;import java.awt.*;import java.io.*;import java.lang.reflect.*;
/** Manual integration check; requires installed Office and a disposable test document. */
public final class Office2010HostSmoke {
 public static void main(String[] args)throws Exception{
  JFrame[] frame={null};NativeOfficeHost[] host={null};
  try{SwingUtilities.invokeAndWait(()->{frame[0]=new JFrame("Office embedding compatibility check");host[0]=new NativeOfficeHost(new File(args[0]),new File(args[1]),args.length>2?args[2]:"auto",reason->System.out.println("HOST ERROR: "+reason));frame[0].add(host[0]);frame[0].setSize(1100,800);frame[0].setVisible(true);});
   Field running=NativeOfficeHost.class.getDeclaredField("running");running.setAccessible(true);Field starting=NativeOfficeHost.class.getDeclaredField("starting");starting.setAccessible(true);
   for(int i=0;i<180&&starting.getBoolean(host[0]);i++)Thread.sleep(500);
   SwingUtilities.invokeAndWait(()->{});if(!running.getBoolean(host[0])){for(Component c:host[0].getComponents())if(c instanceof JLabel)System.out.println(((JLabel)c).getToolTipText());throw new AssertionError("Office failed to embed");}
   System.out.println("PASS: Office document window embedded in Swing");if(args.length>3&&args[3].equals("inspect"))Thread.sleep(45000);Thread.sleep(1500);
   Method command=NativeOfficeHost.class.getDeclaredMethod("command",String.class);command.setAccessible(true);command.invoke(host[0],"close");
  }finally{if(frame[0]!=null)SwingUtilities.invokeAndWait(()->frame[0].dispose());}System.exit(0);
 }
}
