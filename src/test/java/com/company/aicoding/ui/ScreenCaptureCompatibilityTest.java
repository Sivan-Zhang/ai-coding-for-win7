package com.company.aicoding.ui;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.Method;
import java.nio.file.Files;
import javax.swing.*;
import com.sun.jna.Native;
import com.sun.jna.platform.win32.WinDef.HWND;

/** Captures only this test's own window, never the user's desktop. */
public class ScreenCaptureCompatibilityTest {
 public static void main(String[] args)throws Exception {
  System.setProperty("user.home",Files.createTempDirectory("capture-test-").toString());
  BufferedImage black=new BufferedImage(100,100,BufferedImage.TYPE_INT_RGB);
  if(!ScreenCapture.blank(black))throw new AssertionError("Black image not detected");
  Graphics2D g=black.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,100,100);g.dispose();
  if(ScreenCapture.blank(black))throw new AssertionError("White image rejected");
  ScreenshotShortcuts.saveCaptureMode("window");
  ScreenshotShortcuts.save(true,65,java.awt.event.InputEvent.ALT_DOWN_MASK);
  if(!"window".equals(ScreenshotShortcuts.captureMode()))throw new AssertionError("Mode lost after shortcut save");
  JFrame frame=new JFrame("Capture compatibility test");
  try {
   SwingUtilities.invokeAndWait(()->{frame.setContentPane(new JPanel(){protected void paintComponent(Graphics graphics){graphics.setColor(Color.RED);graphics.fillRect(0,0,getWidth(),getHeight());}});frame.setSize(320,220);frame.setVisible(true);frame.validate();});
   HWND hwnd=new HWND(Native.getComponentPointer(frame));
   Method raster=ScreenCapture.class.getDeclaredMethod("raster",Rectangle.class,HWND.class);raster.setAccessible(true);
   BufferedImage image=(BufferedImage)raster.invoke(null,frame.getBounds(),hwnd);
   int center=image.getRGB(image.getWidth()/2,image.getHeight()/2)&0xffffff;
   if(((center>>16)&255)<180||((center>>8)&255)>80)throw new AssertionError("Own-window capture incorrect: "+Integer.toHexString(center));
   System.out.println("PASS: blank detection, capture-mode persistence, Windows own-window rendering");
  } finally {SwingUtilities.invokeAndWait(frame::dispose);}
  System.exit(0);
 }
}
