package com.company.aicoding.ui;
import com.company.aicoding.session.*;
import com.formdev.flatlaf.util.UIScale;
import javax.swing.*;import javax.swing.border.EmptyBorder;import java.awt.*;import java.awt.event.*;import java.awt.datatransfer.StringSelection;import java.io.File;import java.util.*;import java.util.List;import java.util.function.*;
/** Project navigation with single-click conversations and bounded history. */
final class AssistantSidebar extends JPanel {
 private final ProjectStore store;private final BiConsumer<ProjectRecord,ConversationRecord> open;private final Consumer<ProjectRecord> create;private final BooleanSupplier busy;
 private final Runnable newProject, newChat;
 private boolean sortByUpdate;
 private final DefaultListModel<Row> model=new DefaultListModel<>();private final JList<Row> list = new JList<Row>(model) {
  @Override public boolean getScrollableTracksViewportWidth() { return true; }
  @Override public String getToolTipText(MouseEvent event) {
   int index = at(event.getPoint());
   if (isProjectHeading(index)) {
    switch (projectToolAt(event.getX())) {
     case 0: return "新建分组";
     case 1: return allProjectsCollapsed() ? "展开所有分组" : "折叠所有分组";
     case 2: return "项目排序";
     default: return null;
    }
   }
   if (isRecentHeading(index) && atRecentAdd(event.getX())) return "新建对话";
   return super.getToolTipText(event);
  }
 };private static final Set<String> collapsed=new HashSet<>(),all=new HashSet<>();private static String selectedProjectId="";private static int navigationScrollY;private String selectedId="",signature="";private int hover=-1;private javax.swing.Timer timer;
 
 private static final int PAGE_SIZE = 5;
 private boolean recentClosed, projectsClosed, showAllProjects;
 private static final class Row{ProjectRecord project;ConversationRecord chat;int count;boolean more,recent;String section;Row(ProjectRecord p,ConversationRecord c,int n,boolean m){project=p;chat=c;count=n;more=m;}}
 AssistantSidebar(ProjectStore store,Runnable newChat,Runnable newProject,Runnable knowledge,BiConsumer<ProjectRecord,ConversationRecord> open,Consumer<ProjectRecord> create,BooleanSupplier busy){this(store,newChat,newProject,knowledge,()->{},open,create,busy);}
 AssistantSidebar(ProjectStore store,Runnable newChat,Runnable newProject,Runnable knowledge,Runnable recent,BiConsumer<ProjectRecord,ConversationRecord> open,Consumer<ProjectRecord> create,BooleanSupplier busy){
  super(new BorderLayout(0,8));this.store=store;this.open=open;this.create=create;this.busy=busy;this.newProject=newProject;this.newChat=newChat;this.sortByUpdate=store.projectsSortedByUpdate();setBackground(WorkspaceTheme.SIDEBAR);setBorder(WorkspaceTheme.sidebarPadding());
  JPanel actions=new JPanel(new GridLayout(0,1,0,UIScale.scale(3)));actions.setOpaque(false);actions.add(action("新建对话","FileView.fileIcon",newChat));actions.add(action("添加项目","FileView.directoryIcon",newProject));actions.add(action("本地知识库","FileView.hardDriveIcon",knowledge));actions.add(action("近期文档","FileView.fileIcon",recent));JPanel navigation = new JPanel(new BorderLayout(0, UIScale.scale(8)));
  navigation.setOpaque(false);
  navigation.add(actions, BorderLayout.NORTH);
  navigation.add(createSearchField(), BorderLayout.SOUTH);
  add(navigation, BorderLayout.NORTH);
  list.setBackground(getBackground());list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);list.setFixedCellHeight(com.formdev.flatlaf.util.UIScale.scale(30));list.setBorder(new EmptyBorder(4,0,4,0));list.setCellRenderer(new Renderer());JScrollPane scroll=new JScrollPane(list);scroll.setBorder(null);QuietScrollbars.install(scroll);enableProjectDrag();scroll.getVerticalScrollBar().setPreferredSize(new Dimension(com.formdev.flatlaf.util.UIScale.scale(6),0));scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);add(scroll);
  list.addMouseMotionListener(new MouseMotionAdapter(){public void mouseMoved(MouseEvent e){int next=at(e.getPoint());list.setCursor((isProjectHeading(next) && projectToolAt(e.getX()) >= 0) || (isRecentHeading(next) && atRecentAdd(e.getX()))
          ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());if(next!=hover){hover=next;list.repaint();}}});list.addMouseListener(new MouseAdapter(){public void mouseEntered(MouseEvent e){hover=at(e.getPoint());list.repaint();}public void mouseExited(MouseEvent e){hover=-1;list.repaint();}public void mousePressed(MouseEvent e){popup(e);}public void mouseReleased(MouseEvent e){popup(e);}public void mouseClicked(MouseEvent e){if(!SwingUtilities.isLeftMouseButton(e))return;int i=at(e.getPoint());if(i<0)return;Row r=model.get(i);if(isProjectHeading(i)){int tool=projectToolAt(e.getX());if(tool>=0)runProjectTool(tool,i);else{projectsClosed=!projectsClosed;refresh(true);}return;}if(isRecentHeading(i)&&atRecentAdd(e.getX())){newChat.run();return;}if(isRecentHeading(i)){recentClosed=!recentClosed;refresh(true);return;}if(r.more && r.project==null){showAllProjects=!showAllProjects;refresh(true);return;}if(r.section!=null)return;if(r.more){if(!all.add(r.project.getId()))all.remove(r.project.getId());refresh(true);return;}if(r.chat==null){if(e.getX()>list.getWidth()-com.formdev.flatlaf.util.UIScale.scale(38)){create.accept(r.project);}else{if(!collapsed.add(r.project.getId()))collapsed.remove(r.project.getId());selectedProjectId=r.project.getId();refresh(true);}}else {selectedId=r.chat.getId();selectedProjectId=r.project.getId();if(list.getParent() instanceof JViewport)navigationScrollY=((JViewport)list.getParent()).getViewPosition().y;open.accept(r.project,r.chat);list.repaint();}}});refresh(true);
 }
 private final JTextField search = new JTextField();
 private Map<ProjectRecord, List<ConversationRecord>> currentSnapshot = Collections.emptyMap();

 private JTextField createSearchField() {
  search.putClientProperty("JTextField.placeholderText", "搜索对话标题");
  search.putClientProperty("JTextField.showClearButton", true);
  search.putClientProperty("JComponent.roundRect", true);
  search.setMargin(new Insets(5, 10, 5, 10));
  search.getAccessibleContext().setAccessibleName("搜索对话标题");
  search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
   public void insertUpdate(javax.swing.event.DocumentEvent e) { filter(); }
   public void removeUpdate(javax.swing.event.DocumentEvent e) { filter(); }
   public void changedUpdate(javax.swing.event.DocumentEvent e) { filter(); }
   private void filter() { applySnapshot(currentSnapshot, true); }
  });
  search.registerKeyboardAction(e -> search.setText(""), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), WHEN_FOCUSED);
  return search;
 }

 private void showMatches(String query) {
  currentSnapshot.forEach((project, chats) -> {
   for (ConversationRecord chat : chats) {
    if (chat.getTitle().toLowerCase(Locale.ROOT).contains(query)) {
     Row result = new Row(project, chat, 0, false);
     result.recent = store.isRecentProject(project);
     model.addElement(result);
    }
   }
  });
  if (model.isEmpty()) {
   Row empty = new Row(null, null, 0, false);
   empty.section = "未找到匹配的对话";
   model.addElement(empty);
  }
  list.ensureIndexIsVisible(0);
 }

 private boolean isProjectHeading(int index) {
  return index >= 0 && index < model.size() && "项目".equals(model.get(index).section);
 }

 private boolean isRecentHeading(int index) {
  return index >= 0 && index < model.size() && "最近".equals(model.get(index).section);
 }

 private boolean atRecentAdd(int x) {
  return x >= list.getWidth() - UIScale.scale(34) && x < list.getWidth() - UIScale.scale(8);
 }

 private int projectToolAt(int x) {
  int size = UIScale.scale(26);
  int offset = x - (list.getWidth() - UIScale.scale(8) - size * 3);
  return offset < 0 || offset >= size * 3 ? -1 : offset / size;
 }

 private Set<String> projectGroupIds() {
  Set<String> ids = new HashSet<>();
  for (ProjectRecord project : store.loadProjects()) if (!store.isRecentProject(project)) ids.add(project.getId());
  return ids;
 }

 private boolean allProjectsCollapsed() {
  Set<String> ids = projectGroupIds();
  return !ids.isEmpty() && collapsed.containsAll(ids);
 }

 private void setAllProjectsCollapsed(boolean collapse) {
  Set<String> ids = projectGroupIds();
  if (collapse) collapsed.addAll(ids);
  else collapsed.removeAll(ids);
  refresh(true);
 }

 private void runProjectTool(int tool, int index) {
  switch (tool) {
   case 0: newProject.run(); break;
   case 1: setAllProjectsCollapsed(!allProjectsCollapsed()); break;
   case 2:
    Rectangle row = list.getCellBounds(index, index);
    JPopupMenu menu = projectMenu(false);
    menu.show(list, Math.max(0, list.getWidth() - UIScale.scale(8) - menu.getPreferredSize().width),
            row.y + row.height);
    break;
   default: break;
  }
 }

 private JPopupMenu projectMenu(boolean includeActions) {
  JPopupMenu menu = new JPopupMenu();
  if (includeActions) {
   item(menu, "新建分组", newProject);
   item(menu, "折叠所有分组", () -> setAllProjectsCollapsed(true));
   item(menu, "展开所有分组", () -> setAllProjectsCollapsed(false));
   menu.addSeparator();
  }
  ButtonGroup choices = new ButtonGroup();
  for (boolean byUpdate : new boolean[]{true, false}) {
   JRadioButtonMenuItem choice = new JRadioButtonMenuItem(byUpdate ? "更新时间排序" : "手动排序",
           sortByUpdate == byUpdate);
   choices.add(choice);
   menu.add(choice);
   choice.addActionListener(e -> {
    try {
     store.setProjectsSortedByUpdate(byUpdate);
    } catch (java.io.IOException failure) {
     error(failure);
    }
    refresh(true);
   });
  }
  return menu;
 }

 private void paintHeaderTools(Graphics graphics, int width, int height, boolean recent) {
  Graphics2D g = (Graphics2D) graphics.create();
  try {
   int size = UIScale.scale(26);
   int count = recent ? 1 : 3;
   g.translate(width - UIScale.scale(8) - count * size, height / 2.0);
   g.scale(size / 26.0, size / 26.0);
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
   g.setColor(new Color(74, 91, 114));
   g.setStroke(new BasicStroke(1.45f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
   if (recent) {
    g.drawLine(9, 0, 17, 0);
    g.drawLine(13, -4, 13, 4);
    return;
   }
   g.translate(2, 0);
   g.scale(.84, .84);
   java.awt.geom.Path2D folder = new java.awt.geom.Path2D.Double();
   folder.moveTo(13, 6); folder.lineTo(6, 6); folder.quadTo(4, 6, 4, 4);
   folder.lineTo(4, -4); folder.quadTo(4, -6, 6, -6); folder.lineTo(10, -6);
   folder.lineTo(13, -3); folder.lineTo(20, -3); folder.quadTo(22, -3, 22, -1);
   g.draw(folder);
   g.drawLine(18, 0, 18, 8);
   g.drawLine(14, 4, 22, 4);
   g.translate(26 / .84, 0);
   int direction = allProjectsCollapsed() ? -1 : 1;
   for (int side : new int[]{-1, 1}) {
    int tip = side * (direction == 1 ? 2 : 7);
    int tail = side * (direction == 1 ? 7 : 2);
    int wing = tip + side * direction * 4;
    g.drawLine(13 + tip, tip, 13 + tail, tail);
    g.drawLine(13 + tip, tip, 13 + wing, tip);
    g.drawLine(13 + tip, tip, 13 + tip, wing);
   }
   g.translate(26 / .84, 0);
   for (int x = 8; x <= 18; x += 5) g.fill(new java.awt.geom.Ellipse2D.Double(x - 1.15, -1.15, 2.3, 2.3));
  } finally {
   g.dispose();
  }
 }

 private void enableProjectDrag(){
  list.setTransferHandler(new TransferHandler(){
   private Row dragged;
   @Override public int getSourceActions(JComponent component){return MOVE;}
   @Override protected java.awt.datatransfer.Transferable createTransferable(JComponent component){
    dragged = list.getSelectedValue();
    if (dragged == null || dragged.project == null || dragged.more
            || (dragged.chat == null && sortByUpdate)) return null;
    return new StringSelection(dragged.chat == null ? dragged.project.getId() : dragged.chat.getId());
   }
   @Override protected void exportDone(JComponent source, java.awt.datatransfer.Transferable data, int action){
    dragged = null;
   }
   @Override public boolean canImport(TransferSupport support){
    if (dragged == null || !support.isDrop() || support.getComponent() != list
            || !support.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.stringFlavor)) return false;
    int index = ((JList.DropLocation)support.getDropLocation()).getIndex();
    if (index < 0 || index >= model.size()) return false;
    Row target = model.get(index);
    if (dragged.chat == null) return target.project != null && target.chat == null && !target.more
            && !target.project.getId().equals(dragged.project.getId());
    if (target.recent) return !store.isRecentProject(dragged.project);
    return target.project != null && !target.project.getId().equals(dragged.project.getId());
   }
   @Override public boolean importData(TransferSupport support){
    if (!canImport(support)) return false;
    Row target = model.get(((JList.DropLocation)support.getDropLocation()).getIndex());
    try {
     if (dragged.chat == null) {
      store.moveProject(dragged.project.getId(), target.project.getId());
     } else {
      ProjectRecord destination = target.recent ? store.recentProject() : target.project;
      MainFrame.moveSidebarConversation(store, dragged.project.getId(), dragged.chat.getId(), destination);
      collapsed.remove(destination.getId());
     }
     refresh(true);
     return true;
    } catch (Exception failure) {
     JOptionPane.showMessageDialog(AssistantSidebar.this, failure.getMessage(),
             "移动失败", JOptionPane.ERROR_MESSAGE);
     return false;
    }
   }
  });
  list.setDropMode(DropMode.ON);
  if(!GraphicsEnvironment.isHeadless())list.setDragEnabled(true);
 }
 private JButton action(String title,String icon,Runnable run){JButton b=new JButton(title,new SidebarIcon(title.contains("近期文档")?3:title.contains("项目")?1:title.contains("知识")?2:0)) {
  @Override protected void paintComponent(Graphics graphics) {
   ButtonModel state = getModel();
   if (isEnabled() && (title.equals("新建对话") || state.isRollover() || isFocusOwner() || state.isPressed())) {
    Graphics2D g = (Graphics2D)graphics.create();
    try {
     g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
     g.setColor(state.isPressed() && state.isArmed() ? new Color(218,229,245) : state.isRollover() || isFocusOwner() ? new Color(225,233,248) : new Color(228,236,254));
     g.fillRoundRect(1,1,getWidth()-2,getHeight()-2,14,14);
    } finally { g.dispose(); }
   }
   super.paintComponent(graphics);
  }
 };if (title.equals("新建对话")) {
  b.setForeground(new Color(32, 76, 163));
  b.setFont(b.getFont().deriveFont(Font.BOLD));
 }
 b.setRolloverEnabled(true);b.setOpaque(false);b.setHorizontalAlignment(SwingConstants.LEFT);b.setIconTextGap(12);b.setMargin(new Insets(6,12,6,8));b.setFont(WorkspaceTheme.bodyFont().deriveFont(b.getFont().getStyle()));b.setBorderPainted(false);b.setContentAreaFilled(false);b.setFocusPainted(false);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));b.addActionListener(e->run.run());return b;}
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
    for (ProjectRecord project : store.loadProjects()) snapshot.put(project, store.loadStartedConversations(project.getId()));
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
  sortByUpdate = store.projectsSortedByUpdate();
  StringBuilder nextSignature = new StringBuilder().append(sortByUpdate);
  snapshot.forEach((project, chats) -> {
   nextSignature.append(project.getId()).append(project.getName());
   for (ConversationRecord chat : chats) {
    nextSignature.append(chat.getId()).append(chat.getTitle()).append(chat.getUpdatedAt())
            .append(MainFrame.conversationUnread(chat.getId())).append(MainFrame.conversationRunning(chat.getId()));
   }
  });
  if (!force && signature.equals(nextSignature.toString())) return;
  signature = nextSignature.toString();
  currentSnapshot = snapshot;
  model.clear();
  hover = -1;
  String query = search.getText().trim().toLowerCase(Locale.ROOT);
  if (!query.isEmpty()) {
   showMatches(query);
   return;
  }

  Row heading = new Row(null, null, 0, false);
  heading.section = "最近";
  heading.recent = true;
  model.addElement(heading);
  snapshot.forEach((project, chats) -> {
   if (recentClosed || !store.isRecentProject(project)) return;
   int visible = all.contains(project.getId()) ? chats.size() : Math.min(PAGE_SIZE, chats.size());
   for (ConversationRecord chat : chats.subList(0, visible)) {
    Row row = new Row(project, chat, 0, false);
    row.recent = true;
    model.addElement(row);
   }
   if (chats.size() > PAGE_SIZE) {
    Row more = new Row(project, null, chats.size() - PAGE_SIZE, true);
    more.recent = true;
    model.addElement(more);
   }
  });
  if (!recentClosed && model.getSize() == 1) {
   Row empty = new Row(null, null, 0, false);
   empty.section = "暂无对话，可将对话拖到这里";
   empty.recent = true;
   model.addElement(empty);
  }

  Row projects = new Row(null, null, 0, false);
  projects.section = "项目";
  model.addElement(projects);
  List<ProjectRecord> folders = new ArrayList<>(snapshot.keySet());
  folders.removeIf(store::isRecentProject);
  if (sortByUpdate) folders.sort(Comparator.comparingLong((ProjectRecord project) -> {
   List<ConversationRecord> chats = snapshot.get(project);
   return chats.isEmpty() ? project.getLastOpenedAt() : chats.get(0).getUpdatedAt();
  }).reversed());
  int visibleProjects = projectsClosed ? 0 : showAllProjects ? folders.size() : Math.min(PAGE_SIZE, folders.size());
  folders.subList(0, visibleProjects).forEach(project -> {
   List<ConversationRecord> chats = snapshot.get(project);
   model.addElement(new Row(project, null, chats.size(), false));
   if (collapsed.contains(project.getId())) return;
   int max = all.contains(project.getId()) ? chats.size() : Math.min(5, chats.size());
   for (int i = 0; i < max; i++) model.addElement(new Row(project, chats.get(i), 0, false));
   if (chats.size() > 5) model.addElement(new Row(project, null, chats.size() - 5, true));
  });
  if (!projectsClosed && folders.size() > PAGE_SIZE) model.addElement(new Row(null, null, folders.size()-PAGE_SIZE, true));
  final int scrollY = navigationScrollY;
  SwingUtilities.invokeLater(() -> {
   if (list.getParent() instanceof JViewport) {
    JViewport viewport = (JViewport)list.getParent();
    viewport.setViewPosition(new Point(0, Math.min(scrollY, Math.max(0, list.getHeight() - viewport.getHeight()))));
   }
  });
 }
 @Override public void addNotify(){super.addNotify();timer=new javax.swing.Timer(1800,e->{if(isShowing())refresh(false);});timer.start();}
 @Override public void removeNotify(){if(timer!=null)timer.stop();super.removeNotify();}
 private void popup(MouseEvent e){if(!e.isPopupTrigger())return;int i=at(e.getPoint());if(i<0)return;Row r=model.get(i);if(isProjectHeading(i)){projectMenu(true).show(list,e.getX(),e.getY());return;}if(r.more||r.section!=null)return;list.setSelectedIndex(i);JPopupMenu menu=new JPopupMenu();if(r.chat==null){
   item(menu,"新建对话",()->create.accept(r.project));
   item(menu,"修改项目名称…",()->{
    String name=(String)JOptionPane.showInputDialog(this,"项目名称（留空使用目录名）",
            "修改项目名称",JOptionPane.PLAIN_MESSAGE,null,null,r.project.getName());
    if(name==null)return;
    try{MainFrame.renameSidebarProject(store,r.project,name);refresh(true);}catch(java.io.IOException ex){error(ex);}
   });
  }else item(menu,"重命名",()->{if(busy.getAsBoolean())return;String title=JOptionPane.showInputDialog(this,"对话名称",r.chat.getTitle());if(title!=null&&!title.trim().isEmpty())try{store.renameConversation(r.project.getId(),r.chat.getId(),title.trim());refresh(true);}catch(Exception ex){error(ex);}});
  item(menu,r.chat==null?"复制项目路径":"复制对话内容",()->{String text=r.project.getPath();if(r.chat!=null){StringBuilder b=new StringBuilder();for(ConversationMessage m:store.loadConversation(r.project.getId(),r.chat.getId()))b.append(m.getRole()).append(": ").append(m.getContent()).append("\n\n");text=b.toString();}Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text),null);});
  item(menu,"打开工作目录",()->{try{Desktop.getDesktop().open(new File(r.project.getPath()));}catch(Exception ex){error(ex);}});menu.addSeparator();item(menu,r.chat==null?"删除项目记录…":"删除对话…",()->{if(busy.getAsBoolean())return;String detail=r.chat==null?"删除项目记录及本机对话历史，不删除工作目录中的文件。":"将此对话移至回收站。";if(JOptionPane.showConfirmDialog(this,detail,"确认删除",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;try{if(r.chat==null)store.deleteProject(r.project.getId());else store.archiveConversation(r.project.getId(),r.chat.getId());refresh(true);}catch(Exception ex){error(ex);}});menu.show(list,e.getX(),e.getY());}
 private void item(JPopupMenu m,String text,Runnable run){JMenuItem i=new JMenuItem(text);i.addActionListener(e->run.run());m.add(i);}private void error(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"操作失败",JOptionPane.ERROR_MESSAGE);}
 private final Icon openChevron = WorkspaceTheme.sectionChevron(false), closedChevron = WorkspaceTheme.sectionChevron(true);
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
 private final java.time.format.DateTimeFormatter shortDate =
         java.time.format.DateTimeFormatter.ofPattern("M/d");
 private final java.time.format.DateTimeFormatter shortTime =
         java.time.format.DateTimeFormatter.ofPattern("HH:mm");

 private String conversationTime(ConversationRecord chat) {
  if (chat == null || chat.getUpdatedAt() <= 0 || MainFrame.conversationUnread(chat.getId())
          || MainFrame.conversationRunning(chat.getId())) return "";
  java.time.LocalDateTime date = java.time.LocalDateTime.ofInstant(
          java.time.Instant.ofEpochMilli(chat.getUpdatedAt()), java.time.ZoneId.systemDefault());
  return date.format(date.toLocalDate().equals(java.time.LocalDate.now()) ? shortTime : shortDate);
 }

 private final class Renderer extends JPanel implements ListCellRenderer<Row>{JLabel icon=new JLabel(),title=new JLabel(),right=new JLabel();Renderer(){super(new BorderLayout(UIScale.scale(5),0));setBorder(new EmptyBorder(4,10,4,10));add(icon,BorderLayout.WEST);add(title);add(right,BorderLayout.EAST);setOpaque(false);}public Component getListCellRendererComponent(JList<? extends Row> l,Row r,int index,boolean selected,boolean focus){boolean project=r.section==null&&r.chat==null&&!r.more;String text=r.more&&r.project==null?(showAllProjects?"收起更多项目":"显示其余 "+r.count+" 个项目"):r.section!=null?r.section:r.more?(all.contains(r.project.getId())?"收起更多对话":"显示其余 "+r.count+" 个对话"):project?r.project.getName():r.chat.getTitle();title.setText(text.replace('\n',' '));boolean heading=isProjectHeading(index)||isRecentHeading(index);title.setIcon(heading ? (isRecentHeading(index) ? recentClosed : projectsClosed) ? closedChevron : openChevron : null);title.setIconTextGap(UIScale.scale(6));title.setFont(WorkspaceTheme.bodyFont().deriveFont(heading ? Font.BOLD : Font.PLAIN));title.setForeground(heading?new Color(99, 111, 131):r.section!=null?new Color(128, 136, 148):r.more?new Color(121, 131, 145):new Color(40, 46, 55));icon.setIcon(project?folderIcon(collapsed.contains(r.project.getId())):null);icon.setText("");icon.setVisible(project);
 // Align folder glyphs with recent chats, and nested chats with project names.
 int header = UIScale.scale(8);
 int branch = header + openChevron.getIconWidth() + title.getIconTextGap();
 int item = branch + UIScale.scale(13);
 int nested = branch + folderIcon(false).getIconWidth() + ((BorderLayout)getLayout()).getHgap();
 int left = heading ? header : project ? branch
         : r.recent || r.project == null || !search.getText().trim().isEmpty() ? item : nested;
 setBorder(new EmptyBorder(4,left,4,UIScale.scale(6)));
 right.setText(conversationTime(r.chat));
 right.setHorizontalAlignment(SwingConstants.RIGHT);
 right.setFont(WorkspaceTheme.bodyFont().deriveFont(WorkspaceTheme.bodyFont().getSize2D() * 0.9f));
 right.setPreferredSize(new Dimension(UIScale.scale(r.chat == null ? 26 : 39),1));putClientProperty("projectRow",project);putClientProperty("projectHeading",isProjectHeading(index));putClientProperty("recentHeading",isRecentHeading(index));putClientProperty("unread",r.chat!=null&&MainFrame.conversationUnread(r.chat.getId()));putClientProperty("running",r.chat!=null&&MainFrame.conversationRunning(r.chat.getId()));right.setForeground(new Color(117,128,148));putClientProperty("active",r.chat!=null&&r.chat.getId().equals(selectedId));putClientProperty("hover",index==hover);setToolTipText(r.recent && r.section!=null?"可将项目对话拖回最近":text);setSize(Math.max(1,l.getWidth()),l.getFixedCellHeight());doLayout();return this;}protected void paintComponent(Graphics g){if(Boolean.TRUE.equals(getClientProperty("active"))||Boolean.TRUE.equals(getClientProperty("hover"))){Graphics2D copy=(Graphics2D)g.create();copy.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);copy.setColor(Boolean.TRUE.equals(getClientProperty("active"))?new Color(218, 231, 255):new Color(233, 237, 244));copy.fillRoundRect(1,1,getWidth()-2,getHeight()-2,14,14);copy.dispose();}super.paintComponent(g);}protected void paintChildren(Graphics g){doLayout();super.paintChildren(g);boolean recentHeader=Boolean.TRUE.equals(getClientProperty("recentHeading"));if((recentHeader||Boolean.TRUE.equals(getClientProperty("projectHeading")))&&Boolean.TRUE.equals(getClientProperty("hover")))paintHeaderTools(g,getWidth(),getHeight(),recentHeader);if(Boolean.TRUE.equals(getClientProperty("unread"))||Boolean.TRUE.equals(getClientProperty("running"))){g.setColor(Boolean.TRUE.equals(getClientProperty("unread"))?new Color(219,67,67):new Color(84, 117, 164));int size=com.formdev.flatlaf.util.UIScale.scale(9);g.fillOval(right.getX()+(right.getWidth()-size)/2,getHeight()/2-size/2,size,size);}if(Boolean.TRUE.equals(getClientProperty("projectRow"))&&Boolean.TRUE.equals(getClientProperty("hover"))){g.setColor(new Color(78, 95, 120));int x=right.getX()+right.getWidth()/2,y=getHeight()/2;g.drawLine(x-5,y,x+5,y);g.drawLine(x,y-5,x,y+5);}}}
}
