package com.company.aicoding.ui;

import com.company.aicoding.agent.LocalCommandExecutor;
import javax.swing.*;
import java.awt.*;
import java.util.*;

/** One workspace, separate output tabs for concurrently running commands. */
public final class TerminalDock extends JPanel {
    private final JTabbedPane tabs=new JTabbedPane();
    private final Map<String,Entry> entries=new LinkedHashMap<String,Entry>();
    private final LocalCommandExecutor executor;
    private static class Entry{JTextArea output=new JTextArea();String id;boolean ended;JLabel state=new JLabel("启动中");}
    public TerminalDock(LocalCommandExecutor executor){super(new BorderLayout());this.executor=executor;add(tabs);setPreferredSize(new Dimension(600,220));
        javax.swing.Timer timer=new javax.swing.Timer(1500,e->{java.util.List<Entry> copy;synchronized(entries){copy=new ArrayList<Entry>(entries.values());}for(Entry entry:copy)if(entry.id!=null&&!entry.ended)new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{return executor.sessionState(entry.id);}protected void done(){try{String state=get();entry.state.setText(state);entry.ended=!state.equals("运行中");}catch(Exception ignored){entry.state.setText("会话已关闭");entry.ended=true;}}}.execute();});timer.start();
    }
    public String begin(String command){String token=UUID.randomUUID().toString();Entry entry=new Entry();synchronized(entries){entries.put(token,entry);}SwingUtilities.invokeLater(()->{
        entry.output.setEditable(false);entry.output.setFont(new Font(Font.MONOSPACED,Font.PLAIN,com.formdev.flatlaf.util.UIScale.scale(12)));entry.output.setText("$ "+command+"\n");JPanel panel=new JPanel(new BorderLayout());panel.add(new JScrollPane(entry.output));
        JTextField input=new JTextField();input.putClientProperty("JTextField.placeholderText","向此会话发送输入，Enter提交");JButton send=new JButton("发送输入"),stop=new JButton("停止"),clear=new JButton("清屏");JPanel buttons=new JPanel(new FlowLayout(FlowLayout.RIGHT));buttons.add(entry.state);buttons.add(clear);buttons.add(stop);buttons.add(send);JPanel footer=new JPanel(new BorderLayout());footer.add(input);footer.add(buttons,BorderLayout.EAST);panel.add(footer,BorderLayout.SOUTH);
        Runnable submit=()->{if(entry.id==null)return;String value=input.getText();input.setText("");new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{executor.writeUserInput(entry.id,value);return executor.sessionState(entry.id);}protected void done(){try{entry.state.setText(get());}catch(Exception e){entry.state.setText("输入失败");}}}.execute();};send.addActionListener(e->submit.run());input.addActionListener(e->submit.run());clear.addActionListener(e->entry.output.setText(""));stop.addActionListener(e->{if(entry.id!=null)new SwingWorker<Void,Void>(){protected Void doInBackground()throws Exception{executor.stopSession(entry.id);return null;}protected void done(){try{get();entry.state.setText("已停止");}catch(Exception ex){entry.state.setText("停止失败");}}}.execute();});
        String label=command.replace('\n',' ');tabs.addTab(label.substring(0,Math.min(20,label.length())),panel);tabs.setSelectedComponent(panel);
    });return token;}
    public void output(String token,String delta){Entry entry;synchronized(entries){entry=entries.get(token);}if(entry==null)return;SwingUtilities.invokeLater(()->{JScrollBar bar=((JScrollPane)entry.output.getParent().getParent()).getVerticalScrollBar();boolean following=bar.getValue()+bar.getVisibleAmount()>=bar.getMaximum()-24;if(entry.output.getDocument().getLength()>120000)entry.output.replaceRange("[更早日志已从界面移除]\n",0,30000);entry.output.append(delta);if(following)entry.output.setCaretPosition(entry.output.getDocument().getLength());});}
    public void bind(String token,String id,String result){Entry entry;synchronized(entries){entry=entries.get(token);}if(entry==null)return;entry.id=id;SwingUtilities.invokeLater(()->{entry.ended=!result.contains("state=running");entry.state.setText(result.contains("state=running")?"运行中":result.contains("timed_out")?"超时":result.contains("failed")?"失败":"已结束");});}
    public void clear(){synchronized(entries){entries.clear();}tabs.removeAll();}
}
