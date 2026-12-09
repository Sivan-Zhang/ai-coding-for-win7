package com.company.aicoding.ui;

import com.company.aicoding.extension.*;
import com.company.aicoding.office.OfficeRenderer;
import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class ExtensionsDialog extends JDialog {
    private JTabbedPane tabbed;
    public void selectTab(String name){if(tabbed!=null)for(int i=0;i<tabbed.getTabCount();i++)if(tabbed.getTitleAt(i).equals(name)){tabbed.setSelectedIndex(i);break;}}
    private final JPanel skills=new JPanel();private final Set<String> selected;private final SkillStore store=new SkillStore();
    public ExtensionsDialog(JFrame owner,Set<String> selected,Runnable changed){
        super(owner,"技能与工具",true);this.selected=selected;JTabbedPane tabs=new JTabbedPane();tabbed=tabs;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosed(java.awt.event.WindowEvent e){changed.run();}});
        JPanel skillPage = new JPanel(new BorderLayout(8, 8));
        skillPage.add(new JLabel("勾选可在对话中使用的 Skill，也可以在对话中请智码制作新的 Skill。"), BorderLayout.NORTH);
        skills.setLayout(new BoxLayout(skills, BoxLayout.Y_AXIS));
        skillPage.add(new JScrollPane(skills), BorderLayout.CENTER);
        JPanel skillButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton exportSkill = new JButton("导出 Skill 模板…");
        exportSkill.addActionListener(e -> exportSkillTemplate());
        JButton importSkill = new JButton("导入 Skill…");
        skillButtons.add(exportSkill);
        skillButtons.add(importSkill);
        skillPage.add(skillButtons, BorderLayout.SOUTH);
        tabs.addTab("Skill", skillPage);
        refresh();
        importSkill.addActionListener(e->{JFileChooser chooser=new JFileChooser();chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);chooser.setDialogTitle("选择SKILL.md、Skill文件夹或单个Skill的ZIP包");if(chooser.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;File file=chooser.getSelectedFile();importSkill.setEnabled(false);new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{return store.importPackage(file);}protected void done(){importSkill.setEnabled(true);try{selected.add(get());refresh();changed.run();}catch(Exception ex){error(ex);}}}.execute();});
        JPanel libraryPage=new JPanel(new BorderLayout(8,8));JTextArea libraryInfo=new JTextArea();libraryInfo.setEditable(false);libraryInfo.setLineWrap(true);libraryInfo.setWrapStyleWord(true);Runnable updateLibrary=()->{try{libraryInfo.setText("真实模板库（本机保存，创建时使用副本）\n\n"+new com.company.aicoding.office.OfficeLibrary().list()+"\n\n"+com.company.aicoding.office.OfficeAssets.catalog());}catch(IOException ex){libraryInfo.setText(ex.getMessage());}};updateLibrary.run();libraryPage.add(new JScrollPane(libraryInfo));JPanel libraryButtons=new JPanel(new FlowLayout(FlowLayout.RIGHT));JButton importTemplate=new JButton("导入Office模板…"),exportAssets=new JButton("导出离线素材…");libraryButtons.add(importTemplate);libraryButtons.add(exportAssets);libraryPage.add(libraryButtons,BorderLayout.SOUTH);tabs.addTab("模板与素材",libraryPage);
        importTemplate.addActionListener(e->{JFileChooser chooser=new JFileChooser();chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Office模板与示例文档","pptx","potx","docx","dotx","xlsx","xltx"));if(chooser.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;importTemplate.setEnabled(false);new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{return new com.company.aicoding.office.OfficeLibrary().importTemplate(chooser.getSelectedFile());}protected void done(){importTemplate.setEnabled(true);try{get();updateLibrary.run();changed.run();JOptionPane.showMessageDialog(ExtensionsDialog.this,"模板已导入，可在选项→办公模板→本地真实模板选择。");}catch(Exception ex){error(ex);}}}.execute();});
        exportAssets.addActionListener(e->{JFileChooser chooser=new JFileChooser();chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;exportAssets.setEnabled(false);new SwingWorker<Void,Void>(){protected Void doInBackground()throws Exception{com.company.aicoding.office.OfficeAssets.export(new File(chooser.getSelectedFile(),"智码离线素材"));return null;}protected void done(){exportAssets.setEnabled(true);try{get();JOptionPane.showMessageDialog(ExtensionsDialog.this,"离线素材已导出到所选目录下的“智码离线素材”文件夹。");}catch(Exception ex){error(ex);}}}.execute();});
        JPanel mcpPage=new JPanel(new BorderLayout(6,6));JTextArea config=new JTextArea(18,60);config.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));try{config.setText(McpClient.CONFIG.isFile()?new String(Files.readAllBytes(McpClient.CONFIG.toPath()),StandardCharsets.UTF_8):"{\n  \"mcpServers\": {\n    \"example\": {\n      \"disabled\": true,\n      \"url\": \"http://127.0.0.1:8001/mcp\"\n    }\n  }\n}");}catch(IOException ex){config.setText("{\"mcpServers\":{}}");}
        mcpPage.add(new JLabel("支持stdio与Streamable HTTP；配置保存在本机。"),BorderLayout.NORTH);mcpPage.add(new JScrollPane(config));JPanel mcpActions=new JPanel(new FlowLayout(FlowLayout.RIGHT));JButton save=new JButton("保存配置"),test=new JButton("测试服务…");mcpActions.add(save);mcpActions.add(test);mcpPage.add(mcpActions,BorderLayout.SOUTH);tabs.addTab("MCP",mcpPage);
        save.addActionListener(e->{try{McpClient.save(config.getText());changed.run();JOptionPane.showMessageDialog(this,"MCP配置已保存。");}catch(Exception ex){error(ex);}});
        test.addActionListener(e->{String name=JOptionPane.showInputDialog(this,"输入配置中的服务名（测试将连接服务或启动配置的进程）");if(name==null||name.trim().isEmpty())return;String text=config.getText();test.setEnabled(false);new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{try(McpClient client=new McpClient(new com.fasterxml.jackson.databind.ObjectMapper().readTree(text))){return client.list(name.trim());}}protected void done(){test.setEnabled(true);try{JTextArea result=new JTextArea(get(),15,60);result.setEditable(false);result.setLineWrap(true);JOptionPane.showMessageDialog(ExtensionsDialog.this,new JScrollPane(result),"MCP工具",JOptionPane.INFORMATION_MESSAGE);}catch(Exception ex){error(ex);}}}.execute();});
        JPanel renderer=new JPanel(new BorderLayout(8,8));java.util.Properties office=com.company.aicoding.office.OnlineOffice.config();
        JTextField server=new JTextField(office.getProperty("server",com.company.aicoding.office.OnlineOffice.DEFAULT_SERVER));JPasswordField token=new JPasswordField(office.getProperty("token",""));
        JCheckBox remote=new JCheckBox("启用在线文档预览与编辑（ONLYOFFICE）",com.company.aicoding.office.OnlineOffice.enabled());
        JPanel fields=new JPanel(new GridLayout(0,1,0,8));fields.add(remote);fields.add(new JLabel("文档网关地址"));fields.add(server);fields.add(new JLabel("访问密钥（服务端未设置时可留空）"));fields.add(token);JTextField browserPath=new JTextField(office.getProperty("browserPath",""));browserPath.putClientProperty("JTextField.placeholderText","自动：奇安信 → Chrome → Edge → Firefox（不使用IE）");JPanel browserRow=new JPanel(new BorderLayout(6,0));browserRow.add(browserPath);JButton browseBrowser=new JButton("选择浏览器…");browseBrowser.addActionListener(e->{JFileChooser picker=new JFileChooser();picker.setFileSelectionMode(JFileChooser.FILES_ONLY);if(picker.showOpenDialog(this)==JFileChooser.APPROVE_OPTION)browserPath.setText(picker.getSelectedFile().getAbsolutePath());});browserRow.add(browseBrowser,BorderLayout.EAST);fields.add(new JLabel("外部浏览器（可留空自动查找）"));fields.add(browserRow);renderer.add(fields,BorderLayout.NORTH);
        renderer.add(new JLabel("<html>Word、Excel、PPT 使用同一编辑引擎。保存后同步回本地。<br>开启后，打开的办公文档会发送到所配置的服务器。</html>"));
        JButton saveRenderer=new JButton("保存文档服务设置");renderer.add(saveRenderer,BorderLayout.SOUTH);tabs.addTab("预览引擎",renderer);
        saveRenderer.addActionListener(e->{try{com.company.aicoding.office.OnlineOffice.configureBrowser(browserPath.getText());com.company.aicoding.office.OnlineOffice.configure(server.getText(),new String(token.getPassword()),remote.isSelected());OfficeRenderer.configureAll(OfficeRenderer.configuredPath(),"",false);JOptionPane.showMessageDialog(this,"文档服务设置已保存。");}catch(Exception ex){error(ex);}});
        JButton done=new JButton("完成");done.addActionListener(e->{changed.run();dispose();});add(tabs);add(done,BorderLayout.SOUTH);setSize(780,540);Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();setSize(Math.min(getWidth(),screen.width-40),Math.min(getHeight(),screen.height-40));setLocationRelativeTo(owner);
    }
    private void exportSkillTemplate() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择 Skill 模板保存目录");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path target = chooser.getSelectedFile().toPath().resolve("SKILL.md");
        try {
            SkillDraft.exportTemplate(target);
            JOptionPane.showMessageDialog(this, "模板已保存到 " + target + "。修改内容后可直接导入。");
        } catch (FileAlreadyExistsException exists) {
            JOptionPane.showMessageDialog(this, "所选目录已有 SKILL.md，请选择其他目录。", "导出 Skill 模板", JOptionPane.WARNING_MESSAGE);
        } catch (IOException failure) {
            error(failure);
        }
    }
    private void refresh(){skills.removeAll();try{Map<String,String> list=store.list();if(list.isEmpty())skills.add(new JLabel("尚未导入Skill。导入后勾选，应用于后续智码任务。"));for(Map.Entry<String,String> entry:list.entrySet()){JCheckBox box=new JCheckBox(SkillStore.displayName(entry.getKey()),selected.contains(entry.getKey()));box.setToolTipText(entry.getValue());box.addActionListener(e->{if(box.isSelected())selected.add(entry.getKey());else selected.remove(entry.getKey());});skills.add(box);if(!entry.getValue().isEmpty()){JLabel desc=new JLabel(entry.getValue());desc.setForeground(Color.GRAY);skills.add(desc);}}}catch(IOException ex){skills.add(new JLabel(ex.getMessage()));}skills.revalidate();skills.repaint();}
    private void error(Exception ex){Throwable t=ex;while(t.getCause()!=null)t=t.getCause();JTextArea text=new JTextArea(String.valueOf(t.getMessage()),6,50);text.setLineWrap(true);text.setEditable(false);JOptionPane.showMessageDialog(this,new JScrollPane(text),"操作失败",JOptionPane.ERROR_MESSAGE);}
}
