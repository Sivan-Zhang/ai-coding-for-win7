package com.company.aicoding.ui;
import javax.swing.*;import java.awt.*;import java.awt.event.*;import java.util.concurrent.*;
/** Bounded, cancellable close operation; cancelling never disposes the editor itself. */
final class OfficeCloseProgress {
 static final class Result{boolean ok,cancelled;Throwable error;}
 static Result run(Component parent,String title,Callable<?> operation){
  Result result=new Result();JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(parent),title,Dialog.ModalityType.APPLICATION_MODAL);dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);dialog.add(new JLabel("正在保存并关闭…",SwingConstants.CENTER));JButton cancel=new JButton("取消");JButton stopWaiting=new JButton("停止等待并选择关闭方式");JPanel buttons=new JPanel();buttons.add(stopWaiting);buttons.add(cancel);dialog.add(buttons,BorderLayout.SOUTH);dialog.setSize(380,145);dialog.setLocationRelativeTo(parent);
  SwingWorker<Object,Void> worker=new SwingWorker<Object,Void>(){protected Object doInBackground()throws Exception{return operation.call();}protected void done(){if(!result.cancelled)try{get();result.ok=true;}catch(Exception error){result.error=error.getCause()==null?error:error.getCause();}dialog.dispose();}};
  Runnable stop=()->{result.cancelled=true;worker.cancel(true);dialog.dispose();};cancel.addActionListener(e->stop.run());stopWaiting.addActionListener(e->{result.error=new java.io.IOException("已停止等待编辑器响应");stop.run();});dialog.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){stop.run();}});Timer timeout=new Timer(8000,e->{result.error=new java.io.IOException("保存关闭超过8秒，编辑窗口已保留");result.cancelled=true;worker.cancel(true);dialog.dispose();});timeout.setRepeats(false);worker.execute();timeout.start();dialog.setVisible(true);timeout.stop();return result;
 }
 private OfficeCloseProgress(){}
}
