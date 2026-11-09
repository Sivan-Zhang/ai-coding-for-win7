package com.company.aicoding.ui;

import com.company.aicoding.agent.PythonRuntime;
import javax.swing.*;
import java.awt.*;
import java.io.*;

public final class PythonEnvironmentDialog {
    private PythonEnvironmentDialog(){}
    public static void show(Component owner){
        JTextField path=new JTextField(PythonRuntime.configured(),36);
        JPanel panel=new JPanel(new BorderLayout(6,8));
        panel.add(new JLabel("留空使用自带 Python；修改解释器请先保存，再检测。"),BorderLayout.NORTH);
        JButton choose=new JButton("选择解释器");choose.addActionListener(e->{JFileChooser c=new JFileChooser();if(c.showOpenDialog(owner)==JFileChooser.APPROVE_OPTION)path.setText(c.getSelectedFile().getAbsolutePath());});
        JPanel row=new JPanel(new BorderLayout(6,0));row.add(path);row.add(choose,BorderLayout.EAST);panel.add(row);
        panel.add(new JLabel("不修改系统 PATH；补装入口仅操作自带环境，支持本地 wheel 文件。"),BorderLayout.SOUTH);
        Object[] choices={"保存选择","检测环境","安装离线库","取消"};
        int answer=JOptionPane.showOptionDialog(owner,panel,"Python 环境",JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,choices,choices[0]);
        try{
            if(answer==0){if(!path.getText().trim().isEmpty()&&!new File(path.getText().trim()).isFile())throw new IOException("解释器路径不存在");PythonRuntime.configure(path.getText());}
            if(answer==1)check(owner);
            if(answer==2){
                if(!PythonRuntime.configured().isEmpty())throw new IOException("当前选择的是已有 Python。为避免改动该环境，请先保存为空，切回自带环境再安装。");
                JFileChooser c=new JFileChooser();c.setMultiSelectionEnabled(true);c.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Python wheel (*.whl)","whl"));
                if(c.showOpenDialog(owner)!=JFileChooser.APPROVE_OPTION)return;
                java.util.List<String> args=new java.util.ArrayList<String>();java.util.Collections.addAll(args,requiredPython().getAbsolutePath(),"-m","pip","install","--no-index","--upgrade");
                for(File f:c.getSelectedFiles()){if(!f.getName().toLowerCase().endsWith(".whl"))throw new IOException("请选择 wheel 文件");args.add("--find-links");args.add(f.getParent());}for(File f:c.getSelectedFiles())args.add(f.getAbsolutePath());
                run(owner,args.toArray(new String[0]));
            }
        }catch(Exception ex){JOptionPane.showMessageDialog(owner,ex.getMessage(),"Python 环境",JOptionPane.ERROR_MESSAGE);}
    }
    private static File requiredPython()throws IOException{File f=PythonRuntime.executable();if(f==null||!f.isFile())throw new IOException("未找到 Python 解释器");return f;}
    private static void check(Component owner){
        JTextArea text=new JTextArea("正在检测真实导入能力及 Windows 运行前提…",18,72);text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);
        JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(owner),"Python 导入与兼容性检查",Dialog.ModalityType.MODELESS);dialog.add(new JScrollPane(text));
        JButton copy=new JButton("复制诊断结果");copy.addActionListener(e->java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(text.getText()),null));dialog.add(copy,BorderLayout.SOUTH);
        dialog.pack();dialog.setLocationRelativeTo(owner);dialog.setVisible(true);
        new SwingWorker<String,Void>(){protected String doInBackground(){return com.company.aicoding.agent.PythonHealthCheck.report(true);}protected void done(){try{text.setText(get());text.setCaretPosition(0);}catch(Exception ex){text.setText("检测失败："+ex.getMessage());}}}.execute();
    }
    private static void run(Component owner,String[] args){
        JTextArea text=new JTextArea("正在执行，请稍候…",16,72);text.setEditable(false);text.setLineWrap(true);
        JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(owner),"Python 环境结果",Dialog.ModalityType.MODELESS);dialog.add(new JScrollPane(text));dialog.pack();dialog.setLocationRelativeTo(owner);dialog.setVisible(true);
        new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{
            ProcessBuilder b=new ProcessBuilder(args).redirectErrorStream(true);PythonRuntime.apply(b);b.environment().put("PYTHONIOENCODING","utf-8");Process p=b.start();
            ByteArrayOutputStream output=new ByteArrayOutputStream();Thread reader=new Thread(()->{try{byte[] data=new byte[4096];int n;while((n=p.getInputStream().read(data))!=-1){if(output.size()<200000)output.write(data,0,n);}}catch(IOException ignored){}});reader.setDaemon(true);reader.start();
            if(!p.waitFor(120,java.util.concurrent.TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException("执行超时，已停止");}reader.join(2000);return "退出码："+p.exitValue()+"\n"+output.toString("UTF-8");
        }protected void done(){try{text.setText(get());}catch(Exception ex){text.setText("执行失败："+ex.getMessage());}}}.execute();
    }
}
