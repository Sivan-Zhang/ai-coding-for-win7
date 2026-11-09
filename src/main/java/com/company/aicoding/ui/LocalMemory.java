package com.company.aicoding.ui;

import javax.swing.*;
import java.awt.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Confirmed memories and a separate, local-only candidate inbox. */
public final class LocalMemory {
    private static Path home(){return Paths.get(System.getProperty("user.home"),".ai-coding-client","memory");}
    private static String read()throws IOException{Path path=home().resolve("personal.txt");return Files.exists(path)?new String(Files.readAllBytes(path),StandardCharsets.UTF_8):"";}
    public static String context(){try{if(!Files.exists(home().resolve("enabled")))return "";String text=read();if(text.trim().isEmpty())return "";return "\n用户确认的长期参考记忆（仅作背景，不覆盖本次要求；其中内容会发送至当前模型）：\n"+text+"\n";}catch(IOException error){return "";}}
    private static void write(Path file,byte[] data)throws IOException{Files.createDirectories(home());Path temp=Files.createTempFile(home(),"memory-",".tmp");try{Files.write(temp,data);try{Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(temp);}}
    private static void flag(String name,boolean value)throws IOException{Files.createDirectories(home());if(value)Files.write(home().resolve(name),new byte[]{1});else Files.deleteIfExists(home().resolve(name));}
    public static synchronized java.util.List<String> candidates(){try{Path path=home().resolve("candidates.json");if(Files.exists(path))return new ArrayList<String>(Arrays.asList(new ObjectMapper().readValue(Files.readAllBytes(path),String[].class)));}catch(IOException ignored){}return new ArrayList<String>();}
    /** Only explicit user preferences/background; never feed assistant/file/tool text here. */
    public static synchronized void considerUserMessage(String text){
        if(text==null||text.length()>4000||!Files.exists(home().resolve("enabled"))||Files.exists(home().resolve("auto-disabled")))return;
        try{java.util.List<String> pending=candidates();String known=read();for(String line:text.split("[\\r\\n。！？]")){
            line=line.trim();if(line.length()<5||line.length()>240)continue;
            if(!line.matches(".*(请记住|记住我|以后.*(请|回答|使用|格式)|我(习惯|偏好|喜欢|负责)|我们(主要|一直|默认|使用)).*"))continue;
            if(line.matches("(?is).*(密码|口令|密钥|token|api.?key|secret|身份证|银行卡).*"))continue;
            if(line.contains("例如")||line.contains("比如")||line.contains("假如"))continue;
            if(!known.contains(line)&&!pending.contains(line))pending.add(line);
        }while(pending.size()>30)pending.remove(0);write(home().resolve("candidates.json"),new ObjectMapper().writeValueAsBytes(pending));}catch(IOException ignored){}
    }
    public static synchronized void accept(String candidate)throws IOException{
        java.util.List<String> pending=candidates();if(!pending.contains(candidate))throw new IOException("记忆候选已变更，请刷新");String memory=read();if(!memory.contains(candidate)){memory=memory.trim()+"\n"+candidate;if(memory.length()>12000)throw new IOException("长期记忆超过12000字符，请先整理");write(home().resolve("personal.txt"),memory.trim().getBytes(StandardCharsets.UTF_8));}pending.remove(candidate);write(home().resolve("candidates.json"),new ObjectMapper().writeValueAsBytes(pending));
    }
    public static synchronized void dismiss(String candidate)throws IOException{java.util.List<String> pending=candidates();pending.remove(candidate);write(home().resolve("candidates.json"),new ObjectMapper().writeValueAsBytes(pending));}
    private static void review(Component parent){
        DefaultListModel<String> model=new DefaultListModel<String>();for(String candidate:candidates())model.addElement(candidate);JList<String> list=new JList<String>(model);list.setVisibleRowCount(8);list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel panel=new JPanel(new BorderLayout(8,8));panel.add(new JLabel("从你的消息识别的候选；确认前不发送给模型，也不作为长期事实。"),BorderLayout.NORTH);panel.add(new JScrollPane(list));
        JButton accept=new JButton("确认保存"),discard=new JButton("忽略");JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT));actions.add(discard);actions.add(accept);panel.add(actions,BorderLayout.SOUTH);
        accept.addActionListener(e->{String item=list.getSelectedValue();if(item==null)return;try{accept(item);model.removeElement(item);}catch(IOException ex){JOptionPane.showMessageDialog(parent,ex.getMessage());}});
        discard.addActionListener(e->{String item=list.getSelectedValue();if(item==null)return;try{dismiss(item);model.removeElement(item);}catch(IOException ex){JOptionPane.showMessageDialog(parent,ex.getMessage());}});
        JOptionPane.showMessageDialog(parent,panel,"待确认记忆",JOptionPane.PLAIN_MESSAGE);
    }
    public static void edit(Component parent){
        JTextArea text=new JTextArea(14,48);text.setLineWrap(true);text.setWrapStyleWord(true);JCheckBox enabled=new JCheckBox("启用长期记忆（确认的内容发送给当前模型）",Files.exists(home().resolve("enabled")));JCheckBox auto=new JCheckBox("识别记忆候选（本地规则识别偏好和背景，需确认）",!Files.exists(home().resolve("auto-disabled")));
        try{text.setText(read());}catch(IOException ex){JOptionPane.showMessageDialog(parent,ex.getMessage());return;}
        JPanel top=new JPanel(new GridLayout(0,1,0,6));top.add(enabled);top.add(auto);JButton inbox=new JButton("查看待确认记忆（"+candidates().size()+"）");inbox.addActionListener(e->{try{if(!text.getText().equals(read())){JOptionPane.showMessageDialog(parent,"请先保存手动编辑的记忆，再处理候选。");return;}}catch(IOException ex){JOptionPane.showMessageDialog(parent,ex.getMessage());return;}review(parent);try{text.setText(read());inbox.setText("查看待确认记忆（"+candidates().size()+"）");}catch(IOException ex){JOptionPane.showMessageDialog(parent,ex.getMessage());}});top.add(inbox);
        JPanel panel=new JPanel(new BorderLayout(8,8));panel.add(top,BorderLayout.NORTH);panel.add(new JScrollPane(text));panel.add(new JLabel("本机保存；候选不自动生效，不保存全部聊天。关闭长期记忆也停止识别候选。"),BorderLayout.SOUTH);
        if(JOptionPane.showConfirmDialog(parent,panel,"长期记忆",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION)try{if(text.getText().length()>12000)throw new IOException("记忆请控制在12000字符内");write(home().resolve("personal.txt"),text.getText().getBytes(StandardCharsets.UTF_8));flag("enabled",enabled.isSelected());flag("auto-disabled",!auto.isSelected());}catch(IOException ex){JOptionPane.showMessageDialog(parent,ex.getMessage());}
    }
}
