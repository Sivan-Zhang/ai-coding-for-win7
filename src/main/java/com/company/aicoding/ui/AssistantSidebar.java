package com.company.aicoding.ui;
import com.company.aicoding.session.*;
import javax.swing.*;import javax.swing.border.EmptyBorder;import java.awt.*;import java.awt.event.*;import java.awt.datatransfer.StringSelection;import java.io.File;import java.util.*;import java.util.List;import java.util.function.*;
/** Project navigation with single-click conversations and bounded history. */
final class AssistantSidebar extends JPanel {
 private final ProjectStore store;private final BiConsumer<ProjectRecord,ConversationRecord> open;private final Consumer<ProjectRecord> create;private final BooleanSupplier busy;
 private final DefaultListModel<Row> model=new DefaultListModel<>();private final JList<Row> list=new JList<Row>(model){public boolean getScrollableTracksViewportWidth(){return true;}};private static final Set<String> collapsed=new HashSet<>(),all=new HashSet<>();private static String selectedProjectId="";private static int navigationScrollY;private String selectedId="",signature="";private int hover=-1;private javax.swing.Timer timer;
 private String workspaceMode="coding";
 void setWorkspaceMode(String mode){if(!workspaceMode.equals(mode)){workspaceMode=mode;refresh(true);}}
 private java.util.List<ConversationRecord> modeChats(String id){return store.loadStartedConversations(id);}
 private static final class Row{ProjectRecord project;ConversationRecord chat;int count;boolean more,recent;String section;Row(ProjectRecord p,ConversationRecord c,int n,boolean m){project=p;chat=c;count=n;more=m;}}
 AssistantSidebar(ProjectStore store,Runnable newChat,Runnable newProject,Runnable knowledge,BiConsumer<ProjectRecord,ConversationRecord> open,Consumer<ProjectRecord> create,BooleanSupplier busy){this(store,newChat,newProject,knowledge,()->{},open,create,busy);}
 AssistantSidebar(ProjectStore store,Runnable newChat,Runnable newProject,Runnable knowledge,Runnable recent,BiConsumer<ProjectRecord,ConversationRecord> open,Consumer<ProjectRecord> create,BooleanSupplier busy){
  super(new BorderLayout(0,8));this.store=store;this.open=open;this.create=create;this.busy=busy;setBackground(new Color(245, 246, 248));setBorder(new EmptyBorder(8,8,8,8));
  JPanel actions=new JPanel(new GridLayout(0,1,0,1));actions.setOpaque(false);actions.add(action("新建对话","FileView.fileIcon",newChat));actions.add(action("新建项目","FileView.directoryIcon",newProject));actions.add(action("本地知识库","FileView.hardDriveIcon",knowledge));actions.add(action("近期文档","FileView.fileIcon",recent));add(actions,BorderLayout.NORTH);
  list.setBackground(getBackground());list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);list.setFixedCellHeight(com.formdev.flatlaf.util.UIScale.scale(30));list.setBorder(new EmptyBorder(4,0,4,0));list.setCellRenderer(new Renderer());JScrollPane scroll=new JScrollPane(list);scroll.setBorder(null);QuietScrollbars.install(scroll);enableProjectDrag();scroll.getVerticalScrollBar().setPreferredSize(new Dimension(com.formdev.flatlaf.util.UIScale.scale(6),0));scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);add(scroll);
  list.addMouseMotionListener(new MouseMotionAdapter(){public void mouseMoved(MouseEvent e){int next=at(e.getPoint());if(next!=hover){hover=next;list.repaint();}}});list.addMouseListener(new MouseAdapter(){public void mouseEntered(MouseEvent e){hover=at(e.getPoint());list.repaint();}public void mouseExited(MouseEvent e){hover=-1;list.repaint();}public void mousePressed(MouseEvent e){popup(e);}public void mouseReleased(MouseEvent e){popup(e);}public void mouseClicked(MouseEvent e){if(!SwingUtilities.isLeftMouseButton(e))return;int i=at(e.getPoint());if(i<0)return;Row r=model.get(i);if(r.section!=null)return;if(r.more){if(!all.add(r.project.getId()))all.remove(r.project.getId());refresh(true);return;}if(r.chat==null){if(e.getX()>list.getWidth()-com.formdev.flatlaf.util.UIScale.scale(38)){create.accept(r.project);}else{if(!collapsed.add(r.project.getId()))collapsed.remove(r.project.getId());selectedProjectId=r.project.getId();refresh(true);}}else {selectedId=r.chat.getId();selectedProjectId=r.project.getId();if(list.getParent() instanceof JViewport)navigationScrollY=((JViewport)list.getParent()).getViewPosition().y;open.accept(r.project,r.chat);list.repaint();}}});refresh(true);
 }
 private void enableProjectDrag(){
  list.setTransferHandler(new TransferHandler(){
   @Override public int getSourceActions(JComponent component){return MOVE;}
   @Override protected java.awt.datatransfer.Transferable createTransferable(JComponent component){
    Row row=list.getSelectedValue();
    if(row==null||row.project==null||row.chat!=null||row.more||"个人工作".equals(row.project.getName()))return null;
    return new StringSelection(row.project.getId());
   }
   @Override public boolean canImport(TransferSupport support){
    if(!support.isDrop()||!support.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.stringFlavor))return false;
    int index=((JList.DropLocation)support.getDropLocation()).getIndex();
    if(index<0||index>=model.size())return false;
    Row row=model.get(index);
    return row.project!=null&&row.chat==null&&!row.more&&!"个人工作".equals(row.project.getName());
   }
   @Override public boolean importData(TransferSupport support){
    if(!canImport(support))return false;
    Row row=model.get(((JList.DropLocation)support.getDropLocation()).getIndex());
    try{
     String id=(String)support.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.stringFlavor);
     store.moveProject(id,row.project.getId());
     refresh(true);
     return true;
    }catch(Exception failure){
     JOptionPane.showMessageDialog(AssistantSidebar.this,failure.getMessage(),"无法调整项目顺序",JOptionPane.ERROR_MESSAGE);
     return false;
    }
   }
  });
  list.setDropMode(DropMode.ON);
  if(!GraphicsEnvironment.isHeadless())list.setDragEnabled(true);
 }
 private JButton action(String title,String icon,Runnable run){JButton b=new JButton(title,new SidebarIcon(title.contains("近期文档")?3:title.contains("项目")?1:title.contains("知识")?2:0));b.setHorizontalAlignment(SwingConstants.LEFT);b.setIconTextGap(12);b.setMargin(new Insets(6,12,6,8));b.setFont(b.getFont().deriveFont(Font.PLAIN,b.getFont().getSize2D()+1f));b.setBorderPainted(false);b.setContentAreaFilled(false);b.setFocusPainted(false);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));b.addActionListener(e->run.run());return b;}
 private int at(Point p){int i=list.locationToIndex(p);return i>=0&&list.getCellBounds(i,i).contains(p)?i:-1;}
 void selected(String id){selectedId=id==null?"":id;list.repaint();}
 private SwingWorker<Map<ProjectRecord, List<ConversationRecord>>, Void> refreshWorker;
 private boolean refreshQueued;

 void refresh(boolean force) {
  if (refreshWorker != null) {
   refreshQueued |= force;
   return;
  }
  refreshWorker = new SwingWorker<Map<ProjectRecord, List<ConversationRecord>>, Void>() {
   @Override protected Map<ProjectRecord, List<ConversationRecord>> doInBackground() {
    Map<ProjectRecord, List<ConversationRecord>> snapshot = new LinkedHashMap<>();
    for (ProjectRecord project : store.loadProjects()) snapshot.put(project, modeChats(project.getId()));
    return snapshot;
   }
   @Override protected void done() {
    try {
     if (!isCancelled()) applySnapshot(get(), force);
    } catch (java.util.concurrent.ExecutionException failure) {
     java.util.logging.Logger.getLogger(AssistantSidebar.class.getName()).fine("读取侧栏对话列表失败");
    } catch (InterruptedException interrupted) {
     Thread.currentThread().interrupt();
    } finally {
     refreshWorker = null;
     if (refreshQueued) {
      refreshQueued = false;
      refresh(true);
     }
    }
   }
  };
  refreshWorker.execute();
 }

 private void applySnapshot(Map<ProjectRecord, List<ConversationRecord>> snapshot, boolean force) {
  List<ProjectRecord> projects = new ArrayList<>(snapshot.keySet());
  Map<String, List<ConversationRecord>> chats = new HashMap<>();
  for (Map.Entry<ProjectRecord, List<ConversationRecord>> entry : snapshot.entrySet()) {
   chats.put(entry.getKey().getId(), entry.getValue());
  }
  StringBuilder sig=new StringBuilder();for(ProjectRecord p:projects){List<ConversationRecord> c=chats.get(p.getId());sig.append(p.getId()).append(p.getName());for(ConversationRecord r:c)sig.append(r.getId()).append(r.getTitle()).append(r.getUpdatedAt());}for(List<ConversationRecord> group:chats.values())for(ConversationRecord r:group)sig.append(MainFrame.conversationUnread(r.getId())).append(MainFrame.conversationRunning(r.getId()));if(!force&&signature.equals(sig.toString()))return;signature=sig.toString();Point position=new Point(0,navigationScrollY);model.clear();if("office".equals(workspaceMode)){Row heading=new Row(null,null,0,false);heading.section="近期对话";model.addElement(heading);List<Row> recent=new ArrayList<Row>();for(ProjectRecord project:projects)for(ConversationRecord chat:chats.get(project.getId())){Row row=new Row(project,chat,0,false);row.recent=true;recent.add(row);}recent.sort((a,b)->{int time=Long.compare(b.chat.getUpdatedAt(),a.chat.getUpdatedAt());return time!=0?time:a.chat.getId().compareTo(b.chat.getId());});for(int index=0;index<Math.min(6,recent.size());index++)model.addElement(recent.get(index));if(recent.isEmpty()){Row empty=new Row(null,null,0,false);empty.section="暂无对话，点击上方新建";model.addElement(empty);}Row groups=new Row(null,null,0,false);groups.section="按项目查看";model.addElement(groups);}for(ProjectRecord p:projects){List<ConversationRecord> c=chats.get(p.getId());model.addElement(new Row(p,null,c.size(),false));if(collapsed.contains(p.getId()))continue;int max=all.contains(p.getId())?c.size():Math.min(5,c.size());for(int i=0;i<max;i++)model.addElement(new Row(p,c.get(i),0,false));if(c.size()>5)model.addElement(new Row(p,null,c.size()-5,true));}if(position!=null){final Point saved=position;SwingUtilities.invokeLater(()->{if(list.getParent() instanceof JViewport)((JViewport)list.getParent()).setViewPosition(new Point(0,Math.min(saved.y,Math.max(0,list.getHeight()-list.getParent().getHeight()))));});}}
 @Override public void addNotify(){super.addNotify();timer=new javax.swing.Timer(1800,e->{if(isShowing())refresh(false);});timer.start();}
 @Override public void removeNotify(){if(timer!=null)timer.stop();super.removeNotify();}
 private void popup(MouseEvent e){if(!e.isPopupTrigger())return;int i=at(e.getPoint());if(i<0)return;Row r=model.get(i);if(r.more||r.section!=null)return;list.setSelectedIndex(i);JPopupMenu menu=new JPopupMenu();if(r.chat==null)item(menu,"新建对话",()->{create.accept(r.project);});else item(menu,"重命名",()->{if(busy.getAsBoolean())return;String title=JOptionPane.showInputDialog(this,"对话名称",r.chat.getTitle());if(title!=null&&!title.trim().isEmpty())try{store.renameConversation(r.project.getId(),r.chat.getId(),title.trim());refresh(true);}catch(Exception ex){error(ex);}});
  item(menu,r.chat==null?"复制项目路径":"复制对话内容",()->{String text=r.project.getPath();if(r.chat!=null){StringBuilder b=new StringBuilder();for(ConversationMessage m:store.loadConversation(r.project.getId(),r.chat.getId()))b.append(m.getRole()).append(": ").append(m.getContent()).append("\n\n");text=b.toString();}Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text),null);});
  item(menu,"打开工作目录",()->{try{Desktop.getDesktop().open(new File(r.project.getPath()));}catch(Exception ex){error(ex);}});menu.addSeparator();item(menu,r.chat==null?"删除项目记录…":"删除对话…",()->{if(busy.getAsBoolean())return;String detail=r.chat==null?"删除项目记录及本机对话历史，不删除工作目录中的文件。":"将此对话移至回收站。";if(JOptionPane.showConfirmDialog(this,detail,"确认删除",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;try{if(r.chat==null)store.deleteProject(r.project.getId());else store.archiveConversation(r.project.getId(),r.chat.getId());refresh(true);}catch(Exception ex){error(ex);}});menu.show(list,e.getX(),e.getY());}
 private void item(JPopupMenu m,String text,Runnable run){JMenuItem i=new JMenuItem(text);i.addActionListener(e->run.run());m.add(i);}private void error(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"操作失败",JOptionPane.ERROR_MESSAGE);}
 private Icon folderIcon(final boolean closed){
  final Icon folder=new SidebarIcon(closed?1:4);
  final int gap=com.formdev.flatlaf.util.UIScale.scale(13);
  return new Icon(){
   public int getIconWidth(){return folder.getIconWidth()+gap;}
   public int getIconHeight(){return folder.getIconHeight();}
   public void paintIcon(Component c,Graphics graphics,int x,int y){
    Graphics2D g=(Graphics2D)graphics.create();try{
     g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g.setColor(new Color(112,123,140));
     g.setStroke(new BasicStroke(com.formdev.flatlaf.util.UIScale.scale(1.25f),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
     float unit=com.formdev.flatlaf.util.UIScale.scale(1f),cx=x+4*unit,cy=y+getIconHeight()/2f;
     java.awt.geom.Path2D path=new java.awt.geom.Path2D.Float();
     if(closed){path.moveTo(cx-1.5f*unit,cy-3*unit);path.lineTo(cx+1.5f*unit,cy);path.lineTo(cx-1.5f*unit,cy+3*unit);}
     else{path.moveTo(cx-3*unit,cy-1.5f*unit);path.lineTo(cx,cy+1.5f*unit);path.lineTo(cx+3*unit,cy-1.5f*unit);}
     g.draw(path);folder.paintIcon(c,g,x+gap,y);
    }finally{g.dispose();}
   }
  };
 }
 private final class Renderer extends JPanel implements ListCellRenderer<Row>{JLabel icon=new JLabel(),title=new JLabel(),right=new JLabel();Renderer(){super(new BorderLayout(9,0));setBorder(new EmptyBorder(4,10,4,10));add(icon,BorderLayout.WEST);add(title);add(right,BorderLayout.EAST);setOpaque(false);}public Component getListCellRendererComponent(JList<? extends Row> l,Row r,int index,boolean selected,boolean focus){boolean project=r.section==null&&r.chat==null&&!r.more;String text=r.section!=null?r.section:r.more?(all.contains(r.project.getId())?"收起更多对话":"显示其余 "+r.count+" 个对话"):project?r.project.getName():r.chat.getTitle();title.setText(text.replace('\n',' '));title.setFont(l.getFont().deriveFont(project?Font.BOLD:Font.PLAIN,Math.max(10f,l.getFont().getSize2D()-(r.section!=null?2f:1f))));title.setForeground(r.section!=null?new Color(128, 136, 148):r.more?new Color(121, 131, 145):new Color(40, 46, 55));icon.setIcon(project?folderIcon(collapsed.contains(r.project.getId())):null);icon.setText("");icon.setVisible(project);setBorder(new EmptyBorder(4,r.recent||r.section!=null?16:project?10:com.formdev.flatlaf.util.UIScale.scale(29),4,10));right.setText("");right.setPreferredSize(new Dimension(com.formdev.flatlaf.util.UIScale.scale(26),1));putClientProperty("projectRow",project);putClientProperty("unread",r.chat!=null&&MainFrame.conversationUnread(r.chat.getId()));putClientProperty("running",r.chat!=null&&MainFrame.conversationRunning(r.chat.getId()));right.setForeground(new Color(100,110,125));putClientProperty("active",r.chat!=null&&r.chat.getId().equals(selectedId));putClientProperty("hover",index==hover);setToolTipText(r.recent?text+" · "+r.project.getName():text);setSize(Math.max(1,l.getWidth()),l.getFixedCellHeight());doLayout();return this;}protected void paintComponent(Graphics g){if(Boolean.TRUE.equals(getClientProperty("active"))||Boolean.TRUE.equals(getClientProperty("hover"))){Graphics2D copy=(Graphics2D)g.create();copy.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);copy.setColor(Boolean.TRUE.equals(getClientProperty("active"))?new Color(218, 229, 245):new Color(233, 237, 244));copy.fillRoundRect(1,1,getWidth()-2,getHeight()-2,14,14);copy.dispose();}super.paintComponent(g);}protected void paintChildren(Graphics g){doLayout();super.paintChildren(g);if(Boolean.TRUE.equals(getClientProperty("unread"))||Boolean.TRUE.equals(getClientProperty("running"))){g.setColor(Boolean.TRUE.equals(getClientProperty("unread"))?new Color(219,67,67):new Color(84, 117, 164));int size=com.formdev.flatlaf.util.UIScale.scale(9);g.fillOval(right.getX()+(right.getWidth()-size)/2,getHeight()/2-size/2,size,size);}if(Boolean.TRUE.equals(getClientProperty("projectRow"))&&Boolean.TRUE.equals(getClientProperty("hover"))){g.setColor(new Color(78, 95, 120));int x=right.getX()+right.getWidth()/2,y=getHeight()/2;g.drawLine(x-5,y,x+5,y);g.drawLine(x,y-5,x,y+5);}}}
}
