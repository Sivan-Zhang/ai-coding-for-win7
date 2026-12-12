package com.company.aicoding.ui;
import javax.swing.*;import javax.swing.table.*;import java.awt.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.io.*;import java.util.*;import java.util.List;

public final class LocalKnowledge {
 private LocalKnowledge(){}
 public static boolean strict(){return mode()==Mode.ONLY;}

 public enum Mode {
  REFERENCE("参考知识库"),
  OFF("关闭知识库"),
  ONLY("仅依靠知识库");

  public final String label;
  Mode(String label){this.label=label;}
  @Override public String toString(){return label;}
 }

 public static Mode mode(){return mode(KnowledgeLibrary.home());}

 static synchronized Mode mode(Path library){
  if(Files.exists(library.resolve("strict")))return Mode.ONLY;
  if(Files.exists(library.resolve("off")))return Mode.OFF;
  return Mode.REFERENCE;
 }

 public static synchronized void setMode(Mode mode)throws IOException{
  Path library=KnowledgeLibrary.home();
  Files.createDirectories(library);
  flag(library,"off",mode==Mode.OFF);
  flag(library,"strict",mode==Mode.ONLY);
  flag(library,"enabled",mode==Mode.REFERENCE);
 }

 public static void strict(boolean value)throws IOException{setMode(value?Mode.ONLY:Mode.REFERENCE);}

 private static void flag(Path library,String name,boolean value)throws IOException{
  Path marker=library.resolve(name);
  if(value)Files.write(marker,new byte[]{1});
  else Files.deleteIfExists(marker);
 }

 private static JLabel modeHelp(){
  JLabel help=new JLabel("?",SwingConstants.CENTER){
   @Override protected void paintComponent(Graphics graphics){
    Graphics2D g=(Graphics2D)graphics.create();
    try{
     g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     int diameter=com.formdev.flatlaf.util.UIScale.scale(18);
     int x=(getWidth()-diameter)/2,y=(getHeight()-diameter)/2;
     g.setColor(new Color(229,235,244));
     g.fillOval(x,y,diameter,diameter);
     g.setColor(new Color(149,167,191));
     g.drawOval(x,y,diameter-1,diameter-1);
    }finally{g.dispose();}
    super.paintComponent(graphics);
   }
  };
  help.setForeground(new Color(66,91,126));
  help.setFont(help.getFont().deriveFont(Font.BOLD));
  help.setPreferredSize(new Dimension(com.formdev.flatlaf.util.UIScale.scale(20),
          com.formdev.flatlaf.util.UIScale.scale(24)));
  help.getAccessibleContext().setAccessibleName("知识库模式说明");
  help.setToolTipText("<html><b>参考知识库（默认推荐）</b><br>有相关资料时加入参考，模型可结合其他信息回答。"
      +"<br><br><b>关闭知识库</b><br>聊天时跳过本地资料检索。"
      +"<br><br><b>仅依靠知识库</b><br>仅依据本次检索到的资料回答，依据不足时会提示。</html>");
  ToolTipManager.sharedInstance().unregisterComponent(help);
  Popup[] visible={null};
  Runnable hide=()->{
   if(visible[0]!=null){visible[0].hide();visible[0]=null;}
  };
  help.addMouseListener(new java.awt.event.MouseAdapter(){
   @Override public void mouseEntered(java.awt.event.MouseEvent event){
    if(!help.isShowing() || visible[0]!=null)return;
    JToolTip tip=help.createToolTip();
    tip.setTipText(help.getToolTipText());
    Point anchor=help.getLocationOnScreen();
    Rectangle usable=help.getGraphicsConfiguration().getBounds();
    Insets insets=Toolkit.getDefaultToolkit().getScreenInsets(help.getGraphicsConfiguration());
    Dimension size=tip.getPreferredSize();
    int x=Math.max(usable.x+insets.left,Math.min(anchor.x,usable.x+usable.width-insets.right-size.width));
    int gap=com.formdev.flatlaf.util.UIScale.scale(4);
    int y=anchor.y+help.getHeight()+gap;
    if(y+size.height>usable.y+usable.height-insets.bottom)y=anchor.y-gap-size.height;
    visible[0]=PopupFactory.getSharedInstance().getPopup(help,tip,x,y);
    visible[0].show();
   }
   @Override public void mouseExited(java.awt.event.MouseEvent event){hide.run();}
  });
  help.addHierarchyListener(event->{if(!help.isShowing())hide.run();});
  return help;
 }

 public static void open(Component owner){
  JDialog dialog=new JDialog(owner instanceof Window?(Window)owner:SwingUtilities.getWindowAncestor(owner),"本地知识库",Dialog.ModalityType.APPLICATION_MODAL);
  JPanel content=new JPanel(new BorderLayout(0,16));content.setBackground(new Color(247,248,250));content.setBorder(BorderFactory.createEmptyBorder(22,26,20,26));
  JPanel top=new JPanel(new BorderLayout(0,18));top.setOpaque(false);JLabel heading=new JLabel("本地知识库",new SidebarIcon(2),SwingConstants.LEFT);heading.setIconTextGap(12);heading.setFont(heading.getFont().deriveFont(Font.BOLD,(float)com.formdev.flatlaf.util.UIScale.scale(22)));top.add(heading,BorderLayout.NORTH);
  JTextField search=new JTextField();search.putClientProperty("JTextField.placeholderText","搜索资料名称或标签");search.setPreferredSize(new Dimension(com.formdev.flatlaf.util.UIScale.scale(420),com.formdev.flatlaf.util.UIScale.scale(36)));
  JComboBox<Mode> modePicker=new JComboBox<Mode>(Mode.values());modePicker.setSelectedItem(mode());modePicker.setPreferredSize(new Dimension(com.formdev.flatlaf.util.UIScale.scale(160),com.formdev.flatlaf.util.UIScale.scale(36)));modePicker.addActionListener(e->{try{setMode((Mode)modePicker.getSelectedItem());}catch(IOException ex){error(dialog,ex);}});
  JComboBox<String> tagsBox=new JComboBox<String>(new String[]{"全部标签"});tagsBox.setPreferredSize(new Dimension(com.formdev.flatlaf.util.UIScale.scale(160),com.formdev.flatlaf.util.UIScale.scale(36)));
  JPanel toolbar=new JPanel(new BorderLayout(18,0));toolbar.setOpaque(false);toolbar.add(search);toolbar.add(tagsBox,BorderLayout.WEST);JPanel modeControls=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));modeControls.setOpaque(false);modeControls.add(new JLabel("知识库模式"));modeControls.add(modeHelp());modeControls.add(modePicker);toolbar.add(modeControls,BorderLayout.EAST);top.add(toolbar,BorderLayout.CENTER);content.add(top,BorderLayout.NORTH);
  List<KnowledgeLibrary.Document> documents=new ArrayList<KnowledgeLibrary.Document>();
  DefaultTableModel model=new DefaultTableModel(new Object[]{"选用","资料名称","标签","格式","导入时间"},0){public Class<?> getColumnClass(int column){return column==0?Boolean.class:String.class;}public boolean isCellEditable(int row,int column){return column==0;}};
  JTable table=new JTable(model);table.setRowHeight(com.formdev.flatlaf.util.UIScale.scale(34));table.setShowGrid(false);table.setIntercellSpacing(new Dimension(0,0));table.getTableHeader().setReorderingAllowed(false);((DefaultTableCellRenderer)table.getTableHeader().getDefaultRenderer()).setHorizontalAlignment(SwingConstants.LEFT);table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);table.setAutoCreateRowSorter(true);table.getColumnModel().getColumn(0).setMaxWidth(60);table.getColumnModel().getColumn(1).setPreferredWidth(250);
  final Runnable[] filterAction={()->{}};final boolean[] loading={false};JLabel status=new JLabel(" ");Runnable refresh=()->{loading[0]=true;try{documents.clear();documents.addAll(KnowledgeLibrary.list(KnowledgeLibrary.home()));Object selectedTag=tagsBox.getSelectedItem();java.util.Set<String> tags=new java.util.TreeSet<String>();for(KnowledgeLibrary.Document d:documents)tags.addAll(tags(d.group));tagsBox.removeAllItems();tagsBox.addItem("全部标签");for(String tag:tags)tagsBox.addItem(tag);if(tags.contains(String.valueOf(selectedTag)))tagsBox.setSelectedItem(selectedTag);model.setRowCount(0);for(KnowledgeLibrary.Document d:documents)model.addRow(new Object[]{d.enabled,d.name,d.group,d.extension.isEmpty()?"旧索引":d.extension.substring(1).toUpperCase(Locale.ROOT),new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(d.importedAt))});long active=documents.stream().filter(d->d.enabled).count();status.setText(documents.size()+" 份资料 · "+active+" 份已选");}catch(Exception ex){error(dialog,ex);}finally{loading[0]=false;filterAction[0].run();}};
  model.addTableModelListener(e->{if(loading[0]||e.getColumn()!=0||e.getFirstRow()<0)return;try{KnowledgeLibrary.Document d=documents.get(e.getFirstRow());d.enabled=Boolean.TRUE.equals(model.getValueAt(e.getFirstRow(),0));KnowledgeLibrary.save(KnowledgeLibrary.home(),d);long active=documents.stream().filter(item->item.enabled).count();status.setText(documents.size()+" 份资料 · "+active+" 份已选");}catch(Exception ex){error(dialog,ex);}});
  filterAction[0]=()->{if(loading[0])return;String query=search.getText().trim().toLowerCase(Locale.ROOT),tag=String.valueOf(tagsBox.getSelectedItem());((TableRowSorter<DefaultTableModel>)table.getRowSorter()).setRowFilter(new RowFilter<DefaultTableModel,Integer>(){public boolean include(Entry<? extends DefaultTableModel,? extends Integer> entry){String name=entry.getStringValue(1),labels=entry.getStringValue(2);return (name+" "+labels).toLowerCase(Locale.ROOT).contains(query)&&("全部标签".equals(tag)||tags(labels).contains(tag));}});};tagsBox.addActionListener(e->filterAction[0].run());
  search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){public void insertUpdate(javax.swing.event.DocumentEvent e){filterAction[0].run();}public void removeUpdate(javax.swing.event.DocumentEvent e){filterAction[0].run();}public void changedUpdate(javax.swing.event.DocumentEvent e){filterAction[0].run();}});
  JScrollPane scroll=new JScrollPane(table);scroll.setBorder(BorderFactory.createLineBorder(new Color(226,231,239)));scroll.getViewport().setBackground(Color.WHITE);content.add(scroll);JPanel bottom=new JPanel(new BorderLayout(0,12));bottom.setOpaque(false);JPanel buttons=new JPanel(new WrapFlowLayout());buttons.setOpaque(false);
  JButton add=new JButton("导入文件 / 文件夹"),view=new JButton("查看原文"),rename=new JButton("名称 / 标签"),remove=new JButton("删除所选"),ask=new JButton("基于知识库提问"),selectAll=new JButton("全选当前分类");
  view.setEnabled(false);rename.setEnabled(false);remove.setEnabled(false);table.getSelectionModel().addListSelectionListener(e->{boolean selected=table.getSelectedRowCount()>0;view.setEnabled(selected);rename.setEnabled(selected);remove.setEnabled(selected);});
  JButton update=new JButton("更新知识库");
  add.setBackground(new Color(66,91,126));
  add.setForeground(Color.WHITE);
  for(JButton button:new JButton[]{add,selectAll,view,rename,remove,ask,update}){
   button.setMargin(new Insets(4,12,4,12));
   Dimension natural=button.getPreferredSize();
   button.setPreferredSize(new Dimension(natural.width,com.formdev.flatlaf.util.UIScale.scale(36)));
   buttons.add(button);
  }
  bottom.add(buttons,BorderLayout.NORTH);
  update.setToolTipText("检查已导入资料的原文件，更新变动的内容和向量索引");
  update.addActionListener(e->KnowledgeIndex.updateNow(KnowledgeLibrary.home()));
  selectAll.addActionListener(e->table.selectAll());
  table.setToolTipText("支持 Ctrl 多选、Shift 连选；按标签筛选后可全选当前分类再批量删除");
  remove.setToolTipText("只删除知识库副本，保留导入来源文件");
  JLabel privacy=new JLabel("资料保存在本机，模型调用范围见检索模型设置。");privacy.setForeground(new Color(115,126,142));JPanel notes=new JPanel(new BorderLayout());notes.setOpaque(false);notes.add(status,BorderLayout.WEST);notes.add(privacy,BorderLayout.EAST);JLabel indexProgress=new JLabel();notes.add(indexProgress,BorderLayout.SOUTH);javax.swing.Timer monitor=new javax.swing.Timer(300,e->indexProgress.setText(KnowledgeIndex.progress));bottom.add(notes,BorderLayout.SOUTH);content.add(bottom,BorderLayout.SOUTH);
  add.addActionListener(e->{JFileChooser picker=new JFileChooser();picker.setMultiSelectionEnabled(true);picker.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);if(picker.showOpenDialog(dialog)!=JFileChooser.APPROVE_OPTION)return;String group=chooseImportTags(dialog,documents,(String)tagsBox.getSelectedItem());if(group==null)return;add.setEnabled(false);status.setText("正在解析资料及保存本地快照…");new SwingWorker<String,Void>(){protected String doInBackground(){StringBuilder errors=new StringBuilder();try{for(File file:KnowledgeLibrary.collectImportFiles(picker.getSelectedFiles()))try{KnowledgeLibrary.importFile(KnowledgeLibrary.home(),file,group);}catch(Exception ex){errors.append(file.getName()).append(": ").append(ex.getMessage()).append('\n');}}catch(Exception ex){errors.append(ex.getMessage());}return errors.toString();}protected void done(){add.setEnabled(true);refresh.run();try{if(!get().isEmpty())JOptionPane.showMessageDialog(dialog,get(),"导入结果",JOptionPane.WARNING_MESSAGE);}catch(Exception ex){error(dialog,ex);}}}.execute();});
  view.addActionListener(e->{int row=table.getSelectedRow();if(row<0)return;KnowledgeLibrary.Document d=documents.get(table.convertRowIndexToModel(row));KnowledgeLibrary.Citation citation=new KnowledgeLibrary.Citation();citation.documentId=d.id;citation.name=d.name;citation.location="完整提取文本";showCitation(dialog,citation);});
  rename.addActionListener(e->{int row=table.getSelectedRow();if(row<0)return;KnowledgeLibrary.Document d=documents.get(table.convertRowIndexToModel(row));JTextField name=new JTextField(d.name),group=new JTextField(d.group);JPanel fields=new JPanel(new GridLayout(0,1,0,6));fields.add(new JLabel("资料名称"));fields.add(name);fields.add(new JLabel("标签"));fields.add(group);if(JOptionPane.showConfirmDialog(dialog,fields,"名称与标签",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;try{if(name.getText().trim().isEmpty())throw new IOException("名称不能为空");d.name=name.getText().trim();d.group=group.getText().trim();KnowledgeLibrary.save(KnowledgeLibrary.home(),d);refresh.run();}catch(Exception ex){error(dialog,ex);}});
  remove.addActionListener(e->{int[] rows=table.getSelectedRows();if(rows.length==0)return;if(JOptionPane.showConfirmDialog(dialog,"删除所选 "+rows.length+" 份知识库资料及本地副本？不会删除导入来源的原文件。","删除资料",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;try{for(int row:rows)KnowledgeLibrary.delete(KnowledgeLibrary.home(),documents.get(table.convertRowIndexToModel(row)));refresh.run();}catch(Exception ex){error(dialog,ex);}});
  ask.addActionListener(e->{try{setMode(Mode.ONLY);dialog.dispose();}catch(IOException ex){error(dialog,ex);}});
  refresh.run();dialog.add(content);GraphicsConfiguration gc=owner.getGraphicsConfiguration();if(gc==null)gc=GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();Rectangle bounds=gc.getBounds();Insets insets=Toolkit.getDefaultToolkit().getScreenInsets(gc);int availableWidth=bounds.width-insets.left-insets.right,availableHeight=bounds.height-insets.top-insets.bottom;
  dialog.setSize(Math.min(com.formdev.flatlaf.util.UIScale.scale(1360),availableWidth-64),Math.min(com.formdev.flatlaf.util.UIScale.scale(850),availableHeight-64));dialog.setMinimumSize(new Dimension(Math.min(com.formdev.flatlaf.util.UIScale.scale(900),availableWidth-64),Math.min(com.formdev.flatlaf.util.UIScale.scale(540),availableHeight-64)));dialog.setResizable(true);dialog.setLocationRelativeTo(owner);KnowledgeIndex.schedule(KnowledgeLibrary.home());monitor.start();try{dialog.setVisible(true);}finally{monitor.stop();}
 }
 private static String chooseImportTags(Component owner,List<KnowledgeLibrary.Document> documents,String currentTag){
  Set<String> known=new TreeSet<>();
  for(KnowledgeLibrary.Document document:documents)known.addAll(tags(document.group));
  known.add("默认知识库");
  JList<String> existing=new JList<>(known.toArray(new String[0]));
  existing.setVisibleRowCount(Math.min(6,known.size()));
  existing.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
  if(known.contains(currentTag))existing.setSelectedValue(currentTag,true);
  JTextField created=new JTextField(26);
  JPanel fields=new JPanel();
  fields.setLayout(new BoxLayout(fields,BoxLayout.Y_AXIS));
  fields.add(new JLabel("选择已有标签（可多选）"));
  fields.add(new JScrollPane(existing));
  fields.add(Box.createVerticalStrut(8));
  fields.add(new JLabel("新建标签（可选，多个用逗号分隔）"));
  fields.add(created);
  if(JOptionPane.showConfirmDialog(owner,fields,"导入资料标签",JOptionPane.OK_CANCEL_OPTION,
          JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION)return null;
  Set<String> chosen=new LinkedHashSet<>(existing.getSelectedValuesList());
  chosen.addAll(tags(created.getText()));
  return chosen.isEmpty()?"默认知识库":String.join("，",chosen);
 }

 public static void showCitation(Component owner,KnowledgeLibrary.Citation citation){
  JTextArea text=new JTextArea(23,70);text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);String body=citation.excerpt;KnowledgeLibrary.Document doc=null;
  try{for(KnowledgeLibrary.Document d:KnowledgeLibrary.list(KnowledgeLibrary.home()))if(d.id.equals(citation.documentId)){doc=d;break;}if(doc!=null)body=new String(Files.readAllBytes(KnowledgeLibrary.home().resolve(doc.id+".txt")),StandardCharsets.UTF_8);else body="资料已从知识库移除；以下为回答时保留的引用片段：\n\n"+body;}catch(Exception ex){body="原文暂不可用；回答时引用片段：\n\n"+body;}
  text.setText(body);int start=citation.excerpt.isEmpty()?-1:body.indexOf(citation.excerpt);if(start>=0){text.setCaretPosition(start);try{text.getHighlighter().addHighlight(start,start+citation.excerpt.length(),new javax.swing.text.DefaultHighlighter.DefaultHighlightPainter(new Color(222,233,250)));}catch(Exception ignored){}}
  JPanel panel=new JPanel(new BorderLayout(0,10));JTextArea heading=new JTextArea(citation.name+" · "+citation.location,2,60);heading.setEditable(false);heading.setOpaque(false);heading.setLineWrap(true);heading.setWrapStyleWord(true);panel.add(heading,BorderLayout.NORTH);panel.add(new JScrollPane(text));JButton open=new JButton("打开导入时的文件快照");KnowledgeLibrary.Document chosen=doc;open.setEnabled(chosen!=null&&!chosen.extension.isEmpty());open.addActionListener(e->{try{Desktop.getDesktop().open(KnowledgeLibrary.snapshot(KnowledgeLibrary.home(),chosen).toFile());}catch(Exception ex){error(owner,ex);}});panel.add(open,BorderLayout.SOUTH);JOptionPane.showMessageDialog(owner,panel,"引用来源",JOptionPane.PLAIN_MESSAGE);
 }
 static java.util.Set<String> tags(String value){java.util.Set<String> tags=new java.util.LinkedHashSet<String>();for(String tag:(value==null?"":value).split("[,，;；]+"))if(!tag.trim().isEmpty())tags.add(tag.trim());return tags;}
 private static void error(Component owner,Exception ex){JOptionPane.showMessageDialog(owner,ex.getMessage(),"知识库",JOptionPane.WARNING_MESSAGE);}
 public static String retrieve(String query){return KnowledgeIndex.search(KnowledgeLibrary.home(),query).context;}
}
