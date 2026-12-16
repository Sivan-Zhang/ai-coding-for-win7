package com.company.aicoding.ui;
import com.formdev.flatlaf.util.UIScale;
import javax.swing.*;import javax.swing.event.*;import java.awt.*;import java.awt.event.*;import java.util.function.BooleanSupplier;

/** Empty conversations are centered; active conversations keep a compact draggable input. */
final class ComposerWorkspace extends JPanel {
 private final Component timeline;private final MascotComposer composer;private final JTextArea text;private final BooleanSupplier empty;
 private final WelcomeGreeting welcome = new WelcomeGreeting();
 private final JComponent divider=new JComponent(){protected void paintComponent(Graphics g){g.setColor(new Color(221,226,233));g.drawLine(0,getHeight()/2,getWidth(),getHeight()/2);}};
 private JPanel modeBar, presetBar;
 private JPanel draftProjectShelf;
 private final JPanel inputSurface;
 private final javax.swing.border.Border normalBorder;
 private final javax.swing.border.Border mergedBorder;
 private java.util.function.Supplier<String> mode;
 private final JButton[] modeButtons=new JButton[3];
 private final JButton[] presetButtons=new JButton[5];
 private static final String[] MODES={"office","coding","database"};
 private static final String[][] PRESET_NAMES={
  {"整理会议纪要","制作汇报PPT","分析Excel","起草工作周报","整理资料提纲"},
  {"梳理项目结构","解释所选代码","定位报错","补充测试","审查改动"},
  {"查看表结构","按月统计","检查数据质量","查询样例数据","对比两组数据"}
 };
 private static final String[][] PRESET_PROMPTS={
  {"请根据我提供的材料整理会议纪要，分为议题、结论和待办事项。负责人或时间未明确时标为待确认。",
   "请根据我提供的资料制作工作汇报 PPT，按工作目标、进展、成果和下一步安排组织内容。",
   "请分析我提供的 Excel，先说明字段含义，再汇总关键指标，标出缺失值和异常情况。","请根据我提供的工作记录起草周报，列出成果、风险和下周计划。","请整理我提供的资料，给出主题提纲、关键结论和待核对事项。"},
  {"请梳理当前项目的目录结构、主要模块和启动入口，并注明你参考的文件。",
   "请解释我选中的代码，说明输入、输出、主要流程和关键依赖。",
   "请根据我提供的报错和相关文件定位原因，给出修复建议与验证步骤。","请为我指定的模块补充测试，覆盖正常、边界和失败场景。","请审查当前改动，优先指出可能引发回归的问题，并注明文件位置。"},
  {"请查看我选中的表，解释字段、主键及表之间的关系。仅执行只读查询。",
   "请根据我指定的业务表按月汇总指标，先确认日期字段与统计口径。仅执行只读查询。",
   "请检查选中表的缺失值、重复记录和异常值，给出统计结果。仅执行只读查询。","请读取所选表的少量样例记录，并说明可用于分析的字段。仅执行只读查询。","请比较我指定的两组数据，说明差异及可能原因。仅执行只读查询。"}
 };
 private int manualHeight=-1,startY,startHeight;
 ComposerWorkspace(Component timeline,JPanel input,JTextArea text,BooleanSupplier empty){inputSurface=input;normalBorder=input.getBorder();Insets pad=input.getInsets();
  mergedBorder=BorderFactory.createEmptyBorder(pad.top,pad.left,pad.bottom,pad.right);this.timeline=timeline;this.text=text;this.empty=empty;setLayout(null);setOpaque(true);setBackground(Color.WHITE);composer=new MascotComposer(input);welcome.setFont(welcome.getFont().deriveFont(Font.BOLD,UIScale.scale(28f)));welcome.setForeground(new Color(23,43,80));add(timeline);add(divider);add(composer);add(welcome);setComponentZOrder(composer,0);setComponentZOrder(divider,0);composer.attachPet(this);
  divider.setCursor(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR));MouseAdapter drag=new MouseAdapter(){public void mousePressed(MouseEvent e){startY=e.getYOnScreen();startHeight=bodyHeight();}public void mouseDragged(MouseEvent e){manualHeight=Math.max(UIScale.scale(110),Math.min(getHeight()/2,startHeight+startY-e.getYOnScreen()));revalidate();repaint();}};divider.addMouseListener(drag);divider.addMouseMotionListener(drag);
  text.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){changed();}public void removeUpdate(DocumentEvent e){changed();}public void changedUpdate(DocumentEvent e){changed();}private void changed(){previewPreset(null);manualHeight=-1;SwingUtilities.invokeLater(()->{revalidate();repaint();});}});
 }
 void setDraftProjectSelector(JComponent selector) {
  draftProjectShelf = new JPanel(new FlowLayout(FlowLayout.LEADING, UIScale.scale(10), 0));
  draftProjectShelf.setOpaque(false);
  draftProjectShelf.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(9), 0, UIScale.scale(2), 0));
  draftProjectShelf.add(selector);
  add(draftProjectShelf);
 }

 void setWelcomeActions(java.util.function.Supplier<String> currentMode,
                        java.util.function.Consumer<String> switchMode){
  mode=currentMode;
  modeBar=new JPanel(new GridLayout(1,3,UIScale.scale(3),0)){
   @Override protected boolean isPaintingOrigin(){return true;}
   @Override protected void paintComponent(Graphics graphics){
    super.paintComponent(graphics);
    paintPill(graphics,getWidth(),getHeight(),new Color(229,235,245));
   }
  };
  modeBar.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3),UIScale.scale(3),UIScale.scale(3),UIScale.scale(3)));
  presetBar=new JPanel(new GridLayout(1,5,UIScale.scale(8),UIScale.scale(6)));
  modeBar.setOpaque(true);
  modeBar.setBackground(getBackground());
  presetBar.setOpaque(false);
  String[] names={"办公模式","智码模式","数据库模式"};
  for(int i=0;i<3;i++){
   final int index=i;
   JButton modeButton=new JButton(names[i]){
    protected void paintComponent(Graphics graphics){
     boolean selected=getModel().isSelected();
     if(selected||getModel().isRollover()){
      paintPill(graphics,getWidth(),getHeight(),selected?Color.WHITE:new Color(248,250,253));
     }
     Graphics2D textGraphics=(Graphics2D)graphics.create();
     try{
      textGraphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      textGraphics.setFont(getFont());
      textGraphics.setColor(selected?new Color(31,74,166):new Color(67,82,107));
      FontMetrics metrics=textGraphics.getFontMetrics();
      textGraphics.drawString(getText(),(getWidth()-metrics.stringWidth(getText()))/2,
              (getHeight()-metrics.getHeight())/2+metrics.getAscent());
      if(hasFocus()){
       textGraphics.setColor(new Color(75,102,140));
       textGraphics.drawRoundRect(2,2,getWidth()-5,getHeight()-5,getHeight()-5,getHeight()-5);
      }
     }finally{textGraphics.dispose();}
    }
   };
   modeButton.putClientProperty("welcomeModeButton",Boolean.TRUE);
   modeButton.setOpaque(false);
   modeButton.setRolloverEnabled(true);
   modeButton.getModel().addChangeListener(e->modeBar.repaint());
   modeButton.setContentAreaFilled(false);
   modeButton.setBorderPainted(false);
   modeButton.setMargin(new Insets(0,0,0,0));
   modeButton.setForeground(new Color(22,29,40));
   modeButton.addActionListener(e->{if(!MODES[index].equals(mode.get()))switchMode.accept(MODES[index]);});
   modeButtons[i]=modeButton;
   modeBar.add(modeButton);
  }
  for(int i=0;i<presetButtons.length;i++){
   final int index=i;
   JButton preset=welcomeButton("");
   preset.addMouseListener(new MouseAdapter() {
    @Override public void mouseEntered(MouseEvent e) {
     if (text.isEditable() && text.isEnabled()) previewPreset(PRESET_PROMPTS[modeIndex()][index]);
    }
    @Override public void mouseExited(MouseEvent e) { previewPreset(null); }
   });
   preset.addActionListener(e->{
    previewPreset(null);
    if(!text.isEditable()||!text.isEnabled())return;
    text.setText(PRESET_PROMPTS[modeIndex()][index]);
    text.setCaretPosition(text.getDocument().getLength());
    text.requestFocusInWindow();
   });
   presetButtons[i]=preset;
   presetBar.add(preset);
  }
  add(modeBar);
  add(presetBar);
  setComponentZOrder(presetBar,1);
 }

 private void previewPreset(String prompt) {
  if (text instanceof ConversationInputArea) ((ConversationInputArea) text).previewPreset(prompt);
 }

 private int modeIndex(){
  if (mode == null) return 0;
  String current=mode.get();
  for(int i=0;i<MODES.length;i++)if(MODES[i].equals(current))return i;
  return 0;
 }

 private static JButton welcomeButton(String label){
  JButton button=new JButton(label);
  button.putClientProperty("JButton.buttonType","roundRect");
  button.setMargin(new Insets(2,5,2,5));
  button.putClientProperty("FlatLaf.style","hoverBackground: #DDE9FC; pressedBackground: #CFDFF8");
  button.setForeground(new Color(40, 55, 81));
  button.setBackground(new Color(236, 241, 249));
  button.setBorderPainted(false);
  button.setOpaque(false);
  button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
  return button;
 }

 private static void paintPill(Graphics graphics,int width,int height,Color color){
  if(width<2||height<2)return;
  Graphics2D g=(Graphics2D)graphics.create();
  try{
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   int radius=height-1;
   g.setColor(color);
   g.fillRoundRect(0,0,width-1,height-1,radius,radius);
  }finally{g.dispose();}
 }

 private int bodyHeight(){if(manualHeight>0)return manualHeight;int width=Math.max(UIScale.scale(200),text.getWidth());int lines=0;FontMetrics fm=text.getFontMetrics(text.getFont());for(String row:text.getText().split("\n",-1))lines+=Math.max(1,(fm.stringWidth(row)+width-1)/width);return Math.min(UIScale.scale(250),Math.max(UIScale.scale(120),composer.chromeHeight()+Math.max(2,lines)*fm.getHeight()));}
 @Override protected void paintComponent(Graphics graphics) {
  super.paintComponent(graphics);
  if (!empty.getAsBoolean()) return;
  Rectangle input = composer.getBounds();
  int band = composer.bandHeight();
  input.y += band;
  input.height -= band;
  Rectangle card = draftProjectShelf == null ? input : input.union(draftProjectShelf.getBounds());
  int arc = UIScale.scale(32);
  WorkspaceBorder.paintSoftShadow(graphics, card, arc, 7);
  Graphics2D g = (Graphics2D) graphics.create();
  try {
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
   int seam = input.y + input.height;
   g.setPaint(draftProjectShelf == null ? Color.WHITE : new GradientPaint(0, seam - UIScale.scale(5), Color.WHITE,
           0, seam + UIScale.scale(9), new Color(245, 247, 251)));
   g.fillRoundRect(card.x, card.y, card.width, card.height, arc, arc);
   g.setColor(new Color(220, 226, 236));
   g.drawRoundRect(card.x, card.y, card.width-1, card.height-1, arc, arc);
  } finally { g.dispose(); }
 }

 public boolean isOptimizedDrawingEnabled(){return false;}
 public void doLayout(){
  boolean fresh=empty.getAsBoolean();
  boolean merged = fresh;
  inputSurface.setOpaque(!merged);
  inputSurface.setBorder(merged ? mergedBorder : normalBorder);
  if(text instanceof ConversationInputArea)((ConversationInputArea)text).setShowHint(fresh);
  int w=getWidth(),h=getHeight();
  int body=Math.min(Math.max(UIScale.scale(100),h/2),bodyHeight());
  int band=composer.bandHeight();
  boolean actions=fresh&&modeBar!=null;
  int width=fresh?Math.min(Math.max(w-UIScale.scale(32),Math.min(w,UIScale.scale(560))),UIScale.scale(810)):w;
  int x=(w-width)/2;
  int shelfOverlap = UIScale.scale(8);
  int selectorHeight = fresh && draftProjectShelf != null
          ? draftProjectShelf.getPreferredSize().height - shelfOverlap : 0;
  if (fresh && h >= UIScale.scale(480)) body = Math.max(body, UIScale.scale(146));
  int edge=h-body;
  int leftInset=UIScale.scale(8);
  int mascotSpace=band>0?UIScale.scale(124):leftInset;
  int presetWidth=Math.min(Math.max(0,width-leftInset-mascotSpace),UIScale.scale(620));
  int presetRows=presetWidth<UIScale.scale(548)?2:1;
  int presetHeight=UIScale.scale(presetRows==1?32:70);
  int presetGap=UIScale.scale(10);
  int mastheadGap=actions?Math.max(band,presetHeight+presetGap)+UIScale.scale(20):band;
  if(fresh){
   int room=Math.max(0,h-body-selectorHeight);
   int minimum=Math.min(room,mastheadGap+UIScale.scale(88));
   edge=Math.min(room,Math.max(minimum,(h-body)/2+UIScale.scale(45)));
  }
  welcome.updateState(modeIndex(), text.getDocument().getLength() == 0);
  welcome.setVisible(fresh && edge-mastheadGap>=UIScale.scale(92));
  timeline.setVisible(!fresh);
  divider.setVisible(!fresh);
  composer.setBounds(x,edge-band,width,body+band);
  timeline.setBounds(0,0,w,Math.max(0,edge-UIScale.scale(4)));
  divider.setBounds(0,Math.max(0,edge-UIScale.scale(3)),w,UIScale.scale(3));
  int top=edge-mastheadGap;
  welcome.setBounds(x,Math.max(0,top-UIScale.scale(95)),width,UIScale.scale(46));
  if(modeBar!=null){
   modeBar.setVisible(actions);
   if (!actions) previewPreset(null);
   presetBar.setVisible(actions);
   if(actions){
    int idx=modeIndex();
    int group=Math.min(Math.max(0,width-12),UIScale.scale(332));
    modeBar.setBounds((w-group)/2,Math.max(0,top-UIScale.scale(42)),group,UIScale.scale(39));
    ((GridLayout)presetBar.getLayout()).setRows(presetRows);
    presetBar.setBounds(x+leftInset,Math.max(0,edge-presetGap-presetHeight),presetWidth,presetHeight);
    for(int i=0;i<modeButtons.length;i++){
     modeButtons[i].setSelected(i==idx);
     modeButtons[i].setFont(modeButtons[i].getFont().deriveFont(i==idx?Font.BOLD:Font.PLAIN));
    }
    for(int i=0;i<presetButtons.length;i++){
     if (!PRESET_NAMES[idx][i].equals(presetButtons[i].getText())) previewPreset(null);
     presetButtons[i].setText(PRESET_NAMES[idx][i]);

    }
   }
  }
  if (draftProjectShelf != null) {
   draftProjectShelf.setVisible(fresh);
   if (fresh) draftProjectShelf.setBounds(x, edge + body - shelfOverlap,
           width, selectorHeight + shelfOverlap);
  }
  composer.doLayout();
 }
 void refresh(){revalidate();repaint();}
}
