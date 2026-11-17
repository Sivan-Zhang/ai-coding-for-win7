package com.company.aicoding.ui;
import javax.swing.*;import java.awt.*;import java.awt.image.BufferedImage;import java.io.*;import java.nio.file.*;import javax.imageio.ImageIO;
public final class Workbench196Smoke {
 public static void main(String[] args)throws Exception{
  Path home=Files.createTempDirectory(new File("tmp").toPath(),"workbench-196-");System.setProperty("user.home",home.toString());System.setProperty("flatlaf.uiScale","1.0");File doc=home.resolve("年度工作总结.md").toFile();Files.write(doc.toPath(),"# 年度工作总结\n".getBytes("UTF-8"));RecentDocuments.record(doc,"生成/修改");final Throwable[] error={null};
  SwingUtilities.invokeAndWait(()->{try{WorkspaceTheme.install();JFrame frame=new JFrame("代码预览检查");frame.setSize(1200,700);JPanel columns=new JPanel(new GridLayout(1,2,12,0));
   FoldableCodePane java=new FoldableCodePane();java.setDiffMode(true);java.setSyntaxPath("Demo.java");java.setCodeText("    1  - public class Demo {\n    2  + public final class Demo {\n    3        // 保留注释与字符串自己的颜色\n    4  -     private String name = \"旧版本\";\n    5  +     private String name = \"新版本\";\n    6        public void send() {\n    7            System.out.println(name);\n    8        }\n    9    }\n");java.zoomBy(2);columns.add(java.createScrollPane());
   FoldableCodePane ts=new FoldableCodePane();ts.setSyntaxPath("report.ts");ts.setCodeText("// TypeScript 使用专用词法器\ninterface Report {\n  title: string;\n  count: number;\n}\n\nexport function createReport(name: string): Report {\n  const total: number = 42;\n  return { title: name, count: total };\n}\n");ts.zoomBy(2);columns.add(ts.createScrollPane());frame.add(columns);frame.setVisible(true);frame.validate();
   BufferedImage picture=new BufferedImage(frame.getWidth(),frame.getHeight(),BufferedImage.TYPE_INT_RGB);Graphics2D g=picture.createGraphics();frame.paint(g);g.dispose();ImageIO.write(picture,"png",home.resolve("code-preview.png").toFile());
   javax.swing.Timer close=new javax.swing.Timer(650,e->{try{for(Window window:Window.getWindows())if(window instanceof JDialog&&window.isShowing()){BufferedImage shot=new BufferedImage(window.getWidth(),window.getHeight(),BufferedImage.TYPE_INT_RGB);Graphics2D draw=shot.createGraphics();window.paint(draw);draw.dispose();ImageIO.write(shot,"png",home.resolve("recent-documents.png").toFile());window.dispose();}}catch(Throwable ex){error[0]=ex;}});close.setRepeats(false);close.start();RecentDocuments.open(frame,file->{});
   if(RecentDocuments.list().size()!=1)throw new AssertionError("Recent document vanished");frame.dispose();
  }catch(Throwable ex){error[0]=ex;for(Window window:Window.getWindows())window.dispose();}});
  if(error[0]!=null)throw new AssertionError(error[0]);System.out.println("PASS: code/diff color and zoom render, recent document manager; screenshots="+home);System.exit(0);
 }
}
