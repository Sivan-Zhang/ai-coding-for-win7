package com.company.aicoding.ui;

import com.company.aicoding.office.*;
import org.apache.poi.xwpf.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xslf.usermodel.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.Color;
import java.awt.Font;
import java.awt.datatransfer.DataFlavor;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.function.Consumer;

/** Local document workspace: lazy previews, copy-only drops and incremental editing. */
public final class OfficePreviewPanel extends JPanel {
    private File file,root,renderedSource;
    private int generation,currentPage;
    private boolean updating,saving;
    private final JLabel title=new JLabel("文档工作区"),badge=new JLabel("预览"),status=new JLabel("拖入文件，或点击上方“打开文件”");
    private final JComboBox<String> pages=new JComboBox<>();
    private final JPanel pageNavigation=new JPanel(new BorderLayout(4,0));
    private final JPanel canvas=new JPanel(new BorderLayout());
    private final JProgressBar busy=new JProgressBar();
    private final JToggleButton edit=new JToggleButton("编辑");
    private final JButton save=new JButton("保存修改"),render=new JButton("排版预览（PDF）"),original=new JButton("返回原文件");
    private OfficeEditSession editSession;
    private TextDocumentSession textSession;
    private TextPreviewPane textPreview;
    private InlineOfficeEditor.Slide slideEditor;
    private volatile NativeOfficeHost nativeHost;
    private final JPanel onlineNotice = new JPanel(new BorderLayout(6, 0));
    private final JLabel onlineFailureText = new JLabel();
    private final JButton openMarket = button("打开软件市场");
    private String lastOnlineFailure = "";
    private OnlineOfficeHost onlineHost;
    private final JButton cancelOfficeOpening = button("取消打开");
    private final java.util.List<JTable> editors=new ArrayList<>();
    private Consumer<File> openRequest=this::open;
    private SwingWorker<?,?> loadWorker,renderWorker;
    public OfficePreviewPanel(Runnable close){
        super(new BorderLayout(0,8));setMinimumSize(new Dimension(270,150));setBackground(new Color(247, 248, 250));setBorder(BorderFactory.createCompoundBorder(new WorkspaceBorder(),BorderFactory.createEmptyBorder(10,10,8,10)));
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("control S"),"saveDocument");getActionMap().put("saveDocument",new AbstractAction(){public void actionPerformed(java.awt.event.ActionEvent e){saveEdits();}});
        badge.setOpaque(true);badge.setBackground(new Color(230, 237, 247));badge.setForeground(new Color(71, 96, 135));badge.setBorder(BorderFactory.createEmptyBorder(3,7,3,7));title.setFont(title.getFont().deriveFont(Font.BOLD));
        JPanel heading=new JPanel(new BorderLayout(8,0));heading.setOpaque(false);JPanel label=new JPanel(new BorderLayout(6,0));label.setOpaque(false);label.add(badge,BorderLayout.WEST);label.add(title);heading.add(label);JButton hide=button("收起");hide.addActionListener(e->{if(confirmDiscard())close.run();});JPanel headingActions=new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        headingActions.setOpaque(false);
        cancelOfficeOpening.setVisible(false);
        cancelOfficeOpening.addActionListener(e->{
            if(!cancelPendingOffice())return;
            edit.setSelected(false);
            openUnchecked(file,true);
        });
        headingActions.add(cancelOfficeOpening);
        headingActions.add(hide);
        heading.add(headingActions,BorderLayout.EAST);
        JPanel tools=new JPanel(new PreviewToolbarLayout());tools.setOpaque(false);JButton choose=button("打开文件"),refresh=button("刷新"),external=button("外部打开"),nativeEdit=button("原生编辑"),mode=button("打开方式"),more=button("更多");
        nativeEdit.addActionListener(e->openNativeOffice());
        mode.addActionListener(e->{JPopupMenu menu=new JPopupMenu();JMenuItem nativeItem=new JMenuItem("本机编辑（Office / WPS）"),view=new JMenuItem("内置预览"),editing=new JMenuItem("内置编辑");nativeItem.addActionListener(a->openNativeOffice());view.addActionListener(a->{if(file!=null&&confirmDiscard()){edit.setSelected(false);openUnchecked(file,true);}});editing.addActionListener(a->{if(file!=null&&confirmDiscard()){try{file=com.company.aicoding.office.OfficeSafety.workingCopy(file);}catch(IOException ex){message("无法创建编辑副本",ex.getMessage());return;}edit.setSelected(true);openUnchecked(file,true);}});JMenuItem onlineItem=new JMenuItem("在线编辑");onlineItem.setEnabled(file!=null&&extension(file).matches("docx|xlsx|pptx")&&OnlineOffice.enabled());onlineItem.addActionListener(a->openOnlineOffice(false));menu.add(onlineItem);menu.add(nativeItem);menu.add(view);menu.add(editing);if(false){JMenuItem serverPreview=new JMenuItem("服务器排版预览");serverPreview.setEnabled(file!=null&&extension(file).matches("docx|xlsx|pptx"));serverPreview.addActionListener(a->renderPdf());menu.add(serverPreview);}menu.addSeparator();JMenuItem ext=new JMenuItem("外部软件打开");ext.addActionListener(a->external.doClick());menu.add(ext);menu.show(mode,0,mode.getHeight());});
        more.addActionListener(e->{JPopupMenu menu=new JPopupMenu();for(AbstractButton source:new AbstractButton[]{refresh,render,original}){JMenuItem item=new JMenuItem(source.getText());item.setEnabled(source.isEnabled());if(source!=original||source.isVisible()){item.addActionListener(a->source.doClick());menu.add(item);}}JMenuItem diagnostics=new JMenuItem("Office / WPS 环境诊断");diagnostics.addActionListener(a->diagnoseOffice());menu.add(diagnostics);menu.addSeparator();JMenuItem closeDocument=new JMenuItem("关闭文档");closeDocument.setEnabled(file!=null);closeDocument.addActionListener(a->{if(confirmDiscard())clear();});menu.add(closeDocument);menu.show(more,0,more.getHeight());});
        for(JComponent c:new JComponent[]{choose,save,mode,more})tools.add(c);original.setVisible(false);edit.setEnabled(false);save.setEnabled(false);render.setEnabled(false);
        JPanel navigation=pageNavigation;navigation.setVisible(false);navigation.setOpaque(false);JButton previous=button("上一页"),next=button("下一页");navigation.add(previous,BorderLayout.WEST);navigation.add(pages);navigation.add(next,BorderLayout.EAST);previous.addActionListener(e->{if(pages.getSelectedIndex()>0)pages.setSelectedIndex(pages.getSelectedIndex()-1);});next.addActionListener(e->{if(pages.getSelectedIndex()+1<pages.getItemCount())pages.setSelectedIndex(pages.getSelectedIndex()+1);});
        JPanel top=new JPanel(new BorderLayout(0,5));top.setOpaque(false);JPanel rows=new JPanel(new BorderLayout(0,5));rows.setOpaque(false);rows.add(tools,BorderLayout.NORTH);rows.add(navigation,BorderLayout.SOUTH);rows.setMaximumSize(new Dimension(Integer.MAX_VALUE,rows.getPreferredSize().height));top.add(heading,BorderLayout.NORTH);top.add(rows,BorderLayout.CENTER);busy.setIndeterminate(true);busy.setPreferredSize(new Dimension(1,3));busy.setVisible(false);top.add(busy,BorderLayout.SOUTH);add(top,BorderLayout.NORTH);
        onlineNotice.add(onlineFailureText,BorderLayout.CENTER);
        JPanel noticeActions=new JPanel(new FlowLayout(FlowLayout.RIGHT,4,0));
        JButton failureDetails=button("查看原因");
        failureDetails.addActionListener(e->{
            JTextArea details=new JTextArea(lastOnlineFailure,8,36);
            details.setEditable(false);
            details.setLineWrap(true);
            details.setWrapStyleWord(true);
            details.setCaretPosition(0);
            JOptionPane.showMessageDialog(this,new JScrollPane(details),"在线 Office 未打开",JOptionPane.WARNING_MESSAGE);
        });
        openMarket.addActionListener(e->PluginMarketDialog.show(SwingUtilities.getWindowAncestor(this)));
        noticeActions.add(failureDetails);
        noticeActions.add(openMarket);
        onlineNotice.add(noticeActions,BorderLayout.EAST);
        onlineNotice.setVisible(false);
        JPanel footer=new JPanel(new BorderLayout());
        footer.add(status,BorderLayout.NORTH);
        footer.add(onlineNotice,BorderLayout.SOUTH);
        canvas.setBackground(new Color(241, 243, 247));add(canvas);status.setForeground(new Color(111, 121, 137));status.setMinimumSize(new Dimension(0,20));add(footer,BorderLayout.SOUTH);setTransferHandler(dropHandler(null));showEmpty("拖入文件预览","Markdown · HTML · Word · Excel · PPT · PDF · 图片");
        choose.addActionListener(e->chooseFile());refresh.addActionListener(e->{if(file!=null)open(file);});external.addActionListener(e->{try{if(file!=null)Desktop.getDesktop().open(file);}catch(Exception ex){message("无法外部打开",ex.getMessage());}});
        edit.addActionListener(e->{if(file==null)return;boolean selected=edit.isSelected();if(!confirmDiscard()){edit.setSelected(!selected);return;}if(selected){try{file=com.company.aicoding.office.OfficeSafety.workingCopy(file);title.setText(file.getName());}catch(IOException ex){edit.setSelected(false);message("无法创建编辑副本",ex.getMessage());return;}}loadPage(file,currentPage);});save.addActionListener(e->saveEdits());render.addActionListener(e->{if(file!=null&&confirmDiscard())renderPdf();});original.addActionListener(e->{if(renderedSource!=null){File source=renderedSource;renderedSource=null;open(source);}});
        pages.addActionListener(e->{if(updating||file==null||pages.getSelectedIndex()<0)return;int nextPage=pages.getSelectedIndex();if(nextPage==currentPage)return;if(!confirmDiscard()){updating=true;pages.setSelectedIndex(currentPage);updating=false;return;}loadPage(file,nextPage);});
    }
    private static JButton button(String label){JButton b=new JButton(label);b.putClientProperty("JButton.buttonType","toolBarButton");b.setMargin(new Insets(4,6,4,6));return b;}
    @Override public void doLayout(){super.doLayout();Component header=((BorderLayout)getLayout()).getLayoutComponent(BorderLayout.NORTH);if(header instanceof Container){layoutHeader((Container)header);if(header.getHeight()!=header.getPreferredSize().height){super.doLayout();layoutHeader((Container)header);}}}
    private static void layoutHeader(Container parent){parent.doLayout();for(Component child:parent.getComponents())if(child instanceof Container)layoutHeader((Container)child);}
    public void setProjectRoot(File root){this.root=root;}
    public void setOpenRequest(Consumer<File> request){openRequest=request;}
    public static boolean supports(File f){return OfficeTools.supports(f)||f.getName().toLowerCase(Locale.ROOT).matches(".*\\.(md|markdown|html?|png|jpe?g|gif|bmp)$");}
    public boolean hasUnsavedChanges(){finishCellEditing();return (nativeHost!=null&&nativeHost.active())||(editSession!=null&&editSession.dirty())||(textPreview!=null&&textPreview.dirty());}
    public boolean isNativeEditing(File target){return nativeHost!=null&&nativeHost.active()&&file!=null&&file.getAbsoluteFile().equals(target.getAbsoluteFile());}
    private void diagnoseOffice(){final File project=root==null?new File(System.getProperty("user.home"),".ai-coding-client/diagnostics"):root;new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{java.nio.file.Files.createDirectories(project.toPath());String result=new OfficeComBridge().environment(project).toPrettyString();java.nio.file.Path cache=project.toPath().resolve(".codewise-office-preview");java.nio.file.Files.createDirectories(cache);java.nio.file.Path report=cache.resolve("office-diagnostics.txt");java.nio.file.Files.write(report,result.getBytes(java.nio.charset.StandardCharsets.UTF_8));return "检测完成；组件注册不代表能够实际嵌入。\n诊断报告："+report+"\n原生打开失败时，另请查看 host-*/diagnostic.log 和 host.log。";}protected void done(){try{JOptionPane.showMessageDialog(OfficePreviewPanel.this,get(),"Office / WPS 环境诊断",JOptionPane.INFORMATION_MESSAGE);}catch(Exception ex){JOptionPane.showMessageDialog(OfficePreviewPanel.this,cause(ex),"Office / WPS 诊断失败",JOptionPane.ERROR_MESSAGE);}}}.execute();}
    private void openNativeOffice(){
        if(file==null||!isWritable(file)||!extension(file).matches("docx|xlsx|pptx")) {
            message("此文件不能本机编辑","请选择项目内的 Word、Excel 或 PPT 文件。");
            return;
        }
        String[] labels={"自动选择","Microsoft Office 2010（32 位）","WPS","用系统关联的软件打开"};
        JComboBox<String> choices=new JComboBox<>(labels);
        JCheckBox remember=new JCheckBox("记住选择");
        java.util.prefs.Preferences preferences=java.util.prefs.Preferences.userNodeForPackage(OfficePreviewPanel.class);
        int saved=preferences.getInt("localOfficeEngine",0);
        choices.setSelectedIndex(Math.max(0,Math.min(saved,labels.length-1)));
        remember.setSelected(preferences.get("localOfficeEngine",null)!=null);
        if(JOptionPane.showConfirmDialog(this,new Object[]{choices,remember},"本机编辑",
                JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION)return;
        if(!confirmDiscard())return;
        int choice=choices.getSelectedIndex();
        if(remember.isSelected())preferences.putInt("localOfficeEngine",choice);
        else preferences.remove("localOfficeEngine");
        try{file=com.company.aicoding.office.OfficeSafety.workingCopy(file);}
        catch(IOException ex){message("无法创建编辑副本",ex.getMessage());return;}
        File target=file;
        if(choice==3){
            new SwingWorker<Void,Void>(){
                protected Void doInBackground() throws Exception{Desktop.getDesktop().open(target);return null;}
                protected void done(){try{get();}catch(Exception ex){message("无法外部打开",cause(ex));}}
            }.execute();
            return;
        }
        openNativeEmbedded(target,new String[]{"auto","office32","wps"}[choice]);
    }

    private void openNativeEmbedded(File target,String engine){
        int expected=++generation;
        if(loadWorker!=null)loadWorker.cancel(true);
        disposeEditors();
        editSession=null;
        editors.clear();
        canvas.removeAll();
        nativeHost=new NativeOfficeHost(root==null?target.getParentFile():root,target,engine,reason->{
            if(expected!=generation)return;
            nativeHost=null;
            edit.setSelected(false);
            openUnchecked(target,true);
            status.setToolTipText(reason);
            message("本机编辑未打开，已返回内置预览",reason);
        });
        title.setText(target.getName());
        canvas.add(nativeHost);
        pages.setEnabled(false);
        edit.setEnabled(false);
        render.setEnabled(false);
        save.setEnabled(true);
        trackOpening(expected);
        canvas.revalidate();
        canvas.repaint();
        message("正在打开本机编辑","可以取消打开，或关闭窗口。");
    }

    private void trackOpening(int expected){
        cancelOfficeOpening.setVisible(true);
        javax.swing.Timer timer=new javax.swing.Timer(150,null);
        timer.addActionListener(event->{
            if(expected!=generation){timer.stop();return;}
            if((nativeHost!=null&&nativeHost.isOpening())||(onlineHost!=null&&onlineHost.isOpening()))return;
            cancelOfficeOpening.setVisible(false);
            timer.stop();
        });
        timer.start();
    }

    private boolean cancelPendingOffice(){
        if(nativeHost!=null&&nativeHost.isOpening()){
            nativeHost.cancelOpening();
            nativeHost=null;
        }else if(onlineHost!=null&&onlineHost.isOpening()){
            onlineHost.close();
            onlineHost=null;
        }else return false;
        generation++;
        cancelOfficeOpening.setVisible(false);
        return true;
    }

    private void disposeEditors(){cancelOfficeOpening.setVisible(false);if(onlineHost!=null){onlineHost.close();onlineHost=null;}if(textPreview!=null)textPreview.disposePreview();if(slideEditor!=null)slideEditor.disposeEditor();textPreview=null;textSession=null;slideEditor=null;}
    private void edited(){boolean dirty=hasUnsavedChanges();save.setEnabled(dirty&&!saving);badge.setText(dirty?"未保存":extension(file).toUpperCase(Locale.ROOT));}
    void saveDocument(){saveEdits();}
    public boolean confirmDiscard(){if(cancelPendingOffice()){edit.setSelected(false);openUnchecked(file,true);return true;}if(onlineHost!=null&&!onlineHost.finish(this))return false;if(nativeHost!=null){if(!nativeHost.confirmClose(this))return false;nativeHost=null;pages.setEnabled(true);}if(saving){message("正在保存","请等待当前保存完成。");return false;}if(!hasUnsavedChanges())return true;boolean discard=JOptionPane.showConfirmDialog(this,"有未保存的修改。是否放弃并继续？\n选择“否”可返回后点击“保存修改”。","未保存修改",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE)==JOptionPane.YES_OPTION;if(discard){editSession=null;save.setEnabled(false);}return discard;}
    public void clear(){if((nativeHost!=null||onlineHost!=null)&&!confirmDiscard())return;onlineNotice.setVisible(false);disposeEditors();generation++;if(loadWorker!=null)loadWorker.cancel(true);if(renderWorker!=null)renderWorker.cancel(true);file=null;pageNavigation.setVisible(false);renderedSource=null;editSession=null;editors.clear();updating=true;pages.removeAllItems();updating=false;edit.setSelected(false);edit.setEnabled(false);save.setEnabled(false);render.setEnabled(false);original.setVisible(false);busy.setVisible(false);title.setText("文档工作区");badge.setText("预览");showEmpty("拖入文件预览","也可点击“打开”选择本地文件");message("拖入文件，或点击上方“打开文件”","");}
    public void open(File target){if(!confirmDiscard())return;onlineNotice.setVisible(false);renderedSource=null;openUnchecked(target,false);}
    private void openUnchecked(File target,boolean keepEdit){
        if(!keepEdit&&target.isFile()&&extension(target).matches("docx|xlsx|pptx")){
            file=target;
            if(OnlineOffice.enabled()){openOnlineOffice(true);return;}
            if(tryNativeFallback(target))return;
        }
        pages.setEnabled(true);pageNavigation.setVisible(true);
        if(!target.isFile()||!supports(target)){message("无法预览","支持Markdown、HTML、DOCX、XLSX、PPTX、PDF及图片。");return;}
        if(renderWorker!=null)renderWorker.cancel(true);if(loadWorker!=null)loadWorker.cancel(true);
        disposeEditors();file=target;editSession=null;editors.clear();if(!keepEdit)edit.setSelected(isWritable(target));edit.setText("直接编辑");edit.setVisible(!extension(target).matches("md|markdown|html?"));final int version=++generation;title.setText(target.getName());title.setToolTipText(target.getAbsolutePath());badge.setText(extension(target).toUpperCase(Locale.ROOT));original.setVisible(renderedSource!=null&&!target.equals(renderedSource));
        edit.setEnabled(isWritable(target));save.setEnabled(false);render.setEnabled(extension(target).matches("docx|xlsx|pptx"));busy.setVisible(true);showEmpty("正在读取…",target.getName());message("正在读取文档…","");
        loadWorker=new SwingWorker<java.util.List<String>,Void>(){
            protected java.util.List<String> doInBackground()throws Exception{if(target.length()>100L*1024*1024)throw new IOException("文件超过100MB，请使用外部软件打开");java.util.List<String> result=new ArrayList<>();String n=extension(target);
                if(n.equals("pptx")){try(XMLSlideShow deck=OfficeTools.loadDeck(target)){for(int i=0;i<deck.getSlides().size();i++)result.add("幻灯片 "+(i+1)+" / "+deck.getSlides().size());}}
                else if(n.equals("xlsx")){try(XSSFWorkbook book=OfficeTools.loadBook(target)){for(Sheet s:book)result.add(s.getSheetName());}}
                else if(n.equals("pdf")){try(PDDocument doc=PDDocument.load(target)){for(int i=0;i<doc.getNumberOfPages();i++)result.add("第 "+(i+1)+" / "+doc.getNumberOfPages()+" 页");}}
                else result.add(n.equals("docx")?"正文与表格":n.matches("md|markdown|html?")?"文档内容":"图片预览");return result;}
            protected void done(){if(version!=generation)return;try{java.util.List<String> names=get();updating=true;pages.removeAllItems();for(String name:names)pages.addItem(name);pages.setSelectedIndex(names.isEmpty()?-1:0);updating=false;currentPage=0;if(names.isEmpty()){busy.setVisible(false);message("文件没有可预览内容","");showEmpty("暂无内容","可以通过对话添加内容");}else loadPage(target,0);}catch(Exception ex){updating=false;failed(ex);}}
        };loadWorker.execute();
    }
    private boolean tryNativeFallback(File target){
        if(!System.getProperty("os.name","").startsWith("Windows")||!isWritable(target))return false;
        try{
            file=com.company.aicoding.office.OfficeSafety.workingCopy(target);
        }catch(IOException ex){
            return false;
        }
        int saved=java.util.prefs.Preferences.userNodeForPackage(OfficePreviewPanel.class).getInt("localOfficeEngine",0);
        String engine=saved==1?"office32":saved==2?"wps":"auto";
        openNativeEmbedded(file,engine);
        return true;
    }

    private void openOnlineOffice(boolean automatic){
        if(file==null||!confirmDiscard())return;
        try{file=com.company.aicoding.office.OfficeSafety.workingCopy(file);}catch(IOException e){if(automatic){edit.setSelected(false);openUnchecked(file,true);}else message("无法创建编辑副本",e.getMessage());return;}
        generation++;if(loadWorker!=null)loadWorker.cancel(true);if(renderWorker!=null)renderWorker.cancel(true);
        disposeEditors();editSession=null;editors.clear();canvas.removeAll();pageNavigation.setVisible(false);busy.setVisible(false);
        title.setText(file.getName());badge.setText("在线编辑");edit.setEnabled(false);save.setEnabled(false);render.setEnabled(false);
        final File target=file;final int expected=generation;
        onlineNotice.setVisible(false);
        onlineHost=new OnlineOfficeHost(file,automatic,text->message(text,""),reason->{
            if(expected!=generation||!target.equals(file))return;
            if(onlineHost!=null)onlineHost.close();
            onlineHost=null;
            if(!automatic||!tryNativeFallback(target)){
                edit.setSelected(false);
                openUnchecked(target,true);
            }
            reportOnlineFailure(reason);
        },reason->{if(expected==generation)reportOnlineFailure(reason);});
        canvas.add(onlineHost);
        trackOpening(expected);
        canvas.revalidate();
        canvas.repaint();
        message("正在打开在线文档…","");
    }
    private void reportOnlineFailure(String reason){
        lastOnlineFailure=reason;
        String lower=reason.toLowerCase(java.util.Locale.ROOT);
        boolean runtime=lower.contains("webview2") &&
                (lower.contains("runtime")||lower.contains("运行时")||lower.contains("运行环境"));
        boolean dotnet=lower.contains(".net framework") &&
                (lower.contains("install")||lower.contains("缺少")||lower.contains("未安装"));
        openMarket.setVisible(runtime||dotnet);
        onlineFailureText.setText(runtime?"WebView2 运行环境缺失或不兼容":dotnet?"需要 .NET Framework 运行环境":"在线 Office 未打开");
        onlineNotice.setVisible(true);
        if(!runtime||!com.company.aicoding.market.PluginManager.automatic())return;
        onlineFailureText.setText("正在从内网市场检查 WebView2…");
        new SwingWorker<String,Void>(){
            protected String doInBackground()throws Exception{
                return com.company.aicoding.market.PluginManager.ensure("webview2");
            }
            protected void done(){
                if(!onlineNotice.isVisible()||!reason.equals(lastOnlineFailure))return;
                try{
                    lastOnlineFailure=reason+"\n\n"+get();
                    onlineFailureText.setText("已检查 WebView2，请查看结果后重试");
                }catch(Exception ex){
                    lastOnlineFailure=reason+"\n\n"+cause(ex);
                    onlineFailureText.setText("WebView2 自动补齐未完成");
                }
            }
        }.execute();
    }

    private static final class PageData{BufferedImage image;String html,note;Object[][] cells;String[] columns;OfficeEditSession editor;TextDocumentSession text;Dimension slideSize;java.util.Map<Integer,java.awt.geom.Rectangle2D> anchors=new HashMap<>();}
    private void loadPage(File target,int index){
        disposeEditors();final int version=++generation;final boolean editing=edit.isSelected();currentPage=index;editSession=null;editors.clear();save.setEnabled(false);busy.setVisible(true);message(editing?"正在准备编辑…":"正在生成预览…","");showEmpty("正在载入…","");
        if(loadWorker!=null)loadWorker.cancel(true);loadWorker=new SwingWorker<PageData,Void>(){
            protected PageData doInBackground()throws Exception{
                PageData data=new PageData();String n=extension(target);data.note="基础预览 · 拖入其他文件可切换";
                if(n.matches("md|markdown|html?")){data.text=TextDocumentSession.load(target);data.note="源码编辑与实时预览 · Ctrl+S 保存 · "+data.text.charset.displayName();return data;}
                if(editing)data.editor=OfficeEditSession.load(target,index);
                if(n.equals("pptx")){try(XMLSlideShow deck=OfficeTools.loadDeck(target)){Dimension size=deck.getPageSize();data.slideSize=size;java.util.List<XSLFShape> shapes=deck.getSlides().get(index).getShapes();for(int s=0;s<shapes.size();s++)if(shapes.get(s) instanceof XSLFTextShape)data.anchors.put(s,((XSLFTextShape)shapes.get(s)).getAnchor());double scale=Math.min(1.5,1600d/Math.max(1,Math.max(size.width,size.height)));data.image=new BufferedImage(Math.max(1,(int)(size.width*scale)),Math.max(1,(int)(size.height*scale)),BufferedImage.TYPE_INT_RGB);Graphics2D g=data.image.createGraphics();try{g.setColor(Color.WHITE);g.fillRect(0,0,data.image.getWidth(),data.image.getHeight());g.scale(scale,scale);com.company.aicoding.office.PreviewFonts.apply(deck.getSlides().get(index));java.util.Map<String,String> fonts=new java.util.HashMap<>();java.util.Set<String> installed=new java.util.HashSet<>(java.util.Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));for(XSLFShape shape:deck.getSlides().get(index).getShapes())if(shape instanceof XSLFTextShape)for(XSLFTextParagraph paragraph:((XSLFTextShape)shape).getTextParagraphs())for(XSLFTextRun run:paragraph.getTextRuns()){String family=run.getFontFamily();if(family!=null&&!installed.contains(family))fonts.put(family,"Dialog");}g.setRenderingHint(org.apache.poi.sl.draw.Drawable.FONT_MAP,fonts);deck.getSlides().get(index).draw(g);}finally{g.dispose();}}data.note="PPT基础绘制 · 复杂效果可能不同；可使用排版预览（PDF）";return data;}
                if(n.equals("pdf")){try(PDDocument doc=PDDocument.load(target)){org.apache.pdfbox.pdmodel.common.PDRectangle bounds=doc.getPage(index).getCropBox();float dpi=(float)Math.min(120,1800d*72/Math.max(1,Math.max(bounds.getWidth(),bounds.getHeight())));data.image=new PDFRenderer(doc).renderImageWithDPI(index,dpi);}data.note="PDF只读预览 · 支持按页浏览和缩放";return data;}
                if(n.matches("png|jpg|jpeg|gif|bmp")){try(javax.imageio.stream.ImageInputStream in=javax.imageio.ImageIO.createImageInputStream(target)){Iterator<javax.imageio.ImageReader> readers=javax.imageio.ImageIO.getImageReaders(in);if(!readers.hasNext())throw new IOException("图片格式不可识别");javax.imageio.ImageReader reader=readers.next();try{reader.setInput(in);int w=reader.getWidth(0),h=reader.getHeight(0);javax.imageio.ImageReadParam param=reader.getDefaultReadParam();int step=Math.max(1,(int)Math.ceil(Math.max(w,h)/2400d));param.setSourceSubsampling(step,step,0,0);data.image=reader.read(0,param);}finally{reader.dispose();}}data.note="图片只读预览";return data;}
                if(n.equals("xlsx")){if(editing){data.note=data.editor.note;return data;}try(XSSFWorkbook book=OfficeTools.loadBook(target)){Sheet sheet=book.getSheetAt(index);int rows=Math.min(1000,sheet.getLastRowNum()+1),cols=1;for(int r=0;r<rows;r++){Row row=sheet.getRow(r);if(row!=null)cols=Math.max(cols,Math.min(100,row.getLastCellNum()));}data.columns=new String[cols+1];data.columns[0]="#";for(int c=0;c<cols;c++)data.columns[c+1]=org.apache.poi.ss.util.CellReference.convertNumToColString(c);data.cells=new Object[rows][cols+1];DataFormatter fmt=new DataFormatter();fmt.setUseCachedValuesForFormulaCells(true);for(int r=0;r<rows;r++){data.cells[r][0]=r+1;Row row=sheet.getRow(r);for(int c=0;c<cols;c++){Cell cell=row==null?null:row.getCell(c);data.cells[r][c+1]=cell==null?"":fmt.formatCellValue(cell);}}}data.note="Excel基础数据预览 · 前1000行/100列 · 不保留原始版式，公式显示缓存值";return data;}
                if(editing){data.note=data.editor.note.isEmpty()?"编辑段落或表格内容，保存时保留原件备份":data.editor.note;return data;}
                try(XWPFDocument doc=OfficeTools.loadDoc(target)){StringBuilder html=new StringBuilder("<html><body style='font-family:Dialog;margin:20px;color:#263445'>");for(IBodyElement item:doc.getBodyElements()){
                    if(item instanceof XWPFParagraph){XWPFParagraph p=(XWPFParagraph)item;String style=p.getStyle(),tag=style!=null&&style.matches("Heading[1-6]")?"h"+style.substring(7):"p";html.append('<').append(tag).append('>').append(escape(p.getText()).replace("\n","<br>")).append("</").append(tag).append('>');}
                    else if(item instanceof XWPFTable){html.append("<table border='1' cellspacing='0' cellpadding='7' width='100%'>");for(XWPFTableRow row:((XWPFTable)item).getRows()){html.append("<tr>");for(XWPFTableCell cell:row.getTableCells())html.append("<td>").append(escape(cell.getText())).append("</td>");html.append("</tr>");}html.append("</table>");}if(html.length()>500000){html.append("<p>内容较长，后文请通过工具分段读取或外部打开。</p>");break;}}data.html=html.append("</body></html>").toString();}data.note="Word基础内容预览 · 非原始排版；排版效果请使用排版预览（PDF）";return data;
            }
            protected void done(){if(version!=generation)return;try{PageData data=get();canvas.removeAll();editSession=data.editor;JComponent preview=null;if(data.image!=null)preview=imagePreview(data.image);else if(data.html!=null){JEditorPane pane=new JEditorPane("text/html",data.html);pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,true);pane.setFont(UIManager.getFont("TextArea.font"));pane.setEditable(false);pane.setCaretPosition(0);JScrollPane scroll=new JScrollPane(pane);scroll.setBorder(BorderFactory.createEmptyBorder());preview=scroll;}else if(data.cells!=null){JTable table=table(new DefaultTableModel(data.cells,data.columns){public boolean isCellEditable(int r,int c){return false;}});preview=new JScrollPane(table);}
                if(data.text!=null){textSession=data.text;textPreview=new TextPreviewPane(data.text,root,isWritable(target),()->edited());canvas.add(textPreview);}
                else if(data.editor!=null&&extension(target).equals("docx")){canvas.add(InlineOfficeEditor.word(data.editor,()->edited(),grid->editGrid(grid)));data.note="Word内容直接编辑 · 点击正文或表格修改 · 保留未改动对象；非Office精确排版";}
                else if(data.editor!=null&&extension(target).equals("pptx")){slideEditor=new InlineOfficeEditor.Slide(data.image,data.slideSize,data.anchors,data.editor,index,()->edited());canvas.add(new JScrollPane(slideEditor));data.note="PPT直接编辑 · 点击蓝框文字区域修改 · 保持原文本框位置；不支持任意版式编辑";}
                else if(data.editor!=null){canvas.add(excelEditor(data.editor.grids.get(0)));}
                else if(preview!=null)canvas.add(preview);
                bindDrops(canvas);busy.setVisible(false);message(data.note,data.note+(isWritable(target)?"":"；项目外文件和PDF/图片只读"));canvas.revalidate();canvas.repaint();
            }catch(Exception ex){failed(ex);}}
        };loadWorker.execute();
    }
    private JComponent editGrid(OfficeEditSession.Grid grid){
        DefaultTableModel model=new DefaultTableModel(grid.values,grid.columns){public boolean isCellEditable(int row,int column){return !saving&&grid.editable(column)&&(!grid.kind.equals("table")||grid.values[row][column]!=null);}public void setValueAt(Object value,int row,int column){super.setValueAt(value,row,column);grid.set(row,column,value);save.setEnabled(editSession!=null&&editSession.dirty()&&!saving);badge.setText(save.isEnabled()?"未保存":extension(file).toUpperCase(Locale.ROOT));}};
        JTable table=table(model);if(!grid.kind.equals("excel")){table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);for(int c=0;c<grid.columns.length-1;c++){table.getColumnModel().getColumn(c).setPreferredWidth(65);table.getColumnModel().getColumn(c).setMaxWidth(110);}int last=grid.columns.length-1;table.getColumnModel().getColumn(last).setCellEditor(new MultilineEditor());table.getColumnModel().getColumn(last).setCellRenderer(new MultilineRenderer());table.setRowHeight(com.formdev.flatlaf.util.UIScale.scale(60));}editors.add(table);return new JScrollPane(table);
    }
    private JComponent excelEditor(OfficeEditSession.Grid grid){
        JComponent scroll=editGrid(grid);JTable table=editors.get(editors.size()-1);table.setShowGrid(true);table.setIntercellSpacing(new Dimension(1,1));table.setRowHeight(com.formdev.flatlaf.util.UIScale.scale(29));table.getTableHeader().setBackground(new Color(240, 243, 248));for(int c=0;c<table.getColumnCount();c++)table.getColumnModel().getColumn(c).setPreferredWidth(com.formdev.flatlaf.util.UIScale.scale(110));
        JLabel address=new JLabel(" A1 ");JTextField formula=new JTextField();formula.setToolTipText("选中单元格后可在此编辑内容或公式，按Enter应用");Runnable selection=()->{int r=table.getSelectedRow(),c=table.getSelectedColumn();if(r<0||c<0)return;address.setText(" "+org.apache.poi.ss.util.CellReference.convertNumToColString(c)+(r+1)+" ");formula.setText(String.valueOf(table.getValueAt(r,c)));};table.getSelectionModel().addListSelectionListener(e->selection.run());table.getColumnModel().getSelectionModel().addListSelectionListener(e->selection.run());formula.addActionListener(e->{int r=table.getSelectedRow(),c=table.getSelectedColumn();if(r>=0&&c>=0)table.setValueAt(formula.getText(),r,c);});
        JPanel bar=new JPanel(new BorderLayout(6,0));bar.add(address,BorderLayout.WEST);bar.add(formula);JPanel panel=new JPanel(new BorderLayout(0,6));panel.add(bar,BorderLayout.NORTH);panel.add(scroll);table.changeSelection(0,0,false,false);return panel;
    }
    private static JTable table(DefaultTableModel model){JTable table=new JTable(model);table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);table.setRowHeight(com.formdev.flatlaf.util.UIScale.scale(26));table.setFillsViewportHeight(true);table.setGridColor(new Color(225, 230, 237));table.setSelectionBackground(new Color(220, 231, 247));table.setSurrendersFocusOnKeystroke(true);table.putClientProperty("terminateEditOnFocusLost",Boolean.TRUE);return table;}
    private void finishCellEditing(){for(JTable table:editors)if(table.isEditing())table.getCellEditor().stopCellEditing();}
    private void saveEdits(){if(nativeHost!=null){nativeHost.save();return;}if(textSession!=null){saveText();return;}finishCellEditing();if(editSession==null||!editSession.dirty()||saving)return;try{file=com.company.aicoding.office.OfficeSafety.workingCopy(file);title.setText(file.getName());}catch(IOException ex){message("无法创建编辑副本",ex.getMessage());return;}final File target=file,project=root;final String spec;try{spec=editSession.serialize();}catch(IOException ex){message("无法保存",ex.getMessage());return;}saving=true;save.setEnabled(false);edit.setEnabled(false);pages.setEnabled(false);busy.setVisible(true);message("正在保存修改…","");new SwingWorker<String,Void>(){
        protected String doInBackground()throws Exception{com.fasterxml.jackson.databind.node.ObjectNode edits=(com.fasterxml.jackson.databind.node.ObjectNode)new com.fasterxml.jackson.databind.ObjectMapper().readTree(spec);edits.put("inPlace",true);return new OfficeTools().write(project,target,edits.toString());}
        protected void done(){saving=false;pages.setEnabled(true);busy.setVisible(false);edit.setEnabled(isWritable(target));try{get();editSession=null;badge.setText("已保存");int page=currentPage;edit.setSelected(true);loadPage(target,page);message("已保存，原件已备份","原件备份位于项目.codewise-office-backups目录");}catch(Exception ex){save.setEnabled(true);message("保存失败",cause(ex));}}
    }.execute();}
    private void saveText(){if(saving||textPreview==null||!textPreview.dirty()||!isWritable(file))return;final TextDocumentSession snapshot=textSession;final String text=textPreview.text();saving=true;textPreview.setSaving(true);save.setEnabled(false);busy.setVisible(true);message("正在保存修改…","");new SwingWorker<Void,Void>(){protected Void doInBackground()throws Exception{snapshot.save(root,text);return null;}protected void done(){saving=false;busy.setVisible(false);if(textPreview!=null)textPreview.setSaving(false);try{get();openUnchecked(snapshot.file,true);}catch(Exception ex){save.setEnabled(true);message("保存失败",cause(ex));JOptionPane.showMessageDialog(OfficePreviewPanel.this,cause(ex),"保存失败",JOptionPane.ERROR_MESSAGE);}}}.execute();}
    private boolean isWritable(File target){try{return root!=null&&target.getCanonicalFile().toPath().startsWith(root.getCanonicalFile().toPath())&&extension(target).matches("docx|xlsx|pptx|md|markdown|html?")&&!target.getCanonicalFile().toPath().toString().contains(".codewise-");}catch(IOException e){return false;}}
    private void renderPdf(){if(file==null||!confirmDiscard())return;final File source=file,project=root==null?source.getParentFile():root;final int version=generation;render.setEnabled(false);message("正在生成PDF预览…","");renderWorker=new SwingWorker<File,Void>(){String result;protected File doInBackground()throws Exception{result=OfficeRenderer.render(project,source);return result.startsWith("PDF预览已生成：")?new File(project,result.substring("PDF预览已生成：".length())):null;}protected void done(){if(version!=generation)return;render.setEnabled(true);try{File pdf=get();if(pdf!=null){renderedSource=source;openUnchecked(pdf,false);}else message("使用基础预览",result);}catch(Exception ex){message("渲染失败",cause(ex));}}};renderWorker.execute();}
    private void chooseFile(){JFileChooser chooser=new JFileChooser(root);chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("文档与图片","docx","xlsx","pptx","pdf","png","jpg","jpeg","gif","bmp","md","markdown","html","htm"));if(chooser.showOpenDialog(this)==JFileChooser.APPROVE_OPTION)openRequest.accept(chooser.getSelectedFile());}
    private TransferHandler dropHandler(TransferHandler fallback){return new TransferHandler(){
        public int getSourceActions(JComponent component){return fallback==null?NONE:fallback.getSourceActions(component);}
        public void exportToClipboard(JComponent component,java.awt.datatransfer.Clipboard clipboard,int action){if(fallback!=null)fallback.exportToClipboard(component,clipboard,action);}
        public boolean canImport(TransferSupport support){if(support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)){if(support.isDrop()){if((support.getSourceDropActions()&COPY)==0)return false;support.setDropAction(COPY);}return true;}return fallback!=null&&fallback.canImport(support);}
        public boolean importData(TransferSupport support){if(!support.isDataFlavorSupported(DataFlavor.javaFileListFlavor))return fallback!=null&&fallback.importData(support);if(!canImport(support))return false;try{@SuppressWarnings("unchecked")java.util.List<File> files=(java.util.List<File>)support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);if(files.size()!=1||!files.get(0).isFile()||!supports(files.get(0))){message("请拖入一个支持的文件","支持Markdown、HTML、Word、Excel、PPT、PDF及常见图片");return false;}openRequest.accept(files.get(0));return true;}catch(Exception ex){message("打开拖入文件失败",cause(ex));return false;}}
    };}
    private void bindDrops(Container parent){if(parent instanceof JComponent){JComponent c=(JComponent)parent;if(!Boolean.TRUE.equals(c.getClientProperty("codewise.dropBound"))){c.setTransferHandler(dropHandler(c.getTransferHandler()));c.putClientProperty("codewise.dropBound",Boolean.TRUE);}}for(Component child:parent.getComponents())if(child instanceof Container)bindDrops((Container)child);}
    private void showEmpty(String main,String sub){canvas.removeAll();JPanel empty=new JPanel(new GridBagLayout());empty.setOpaque(false);JPanel text=new JPanel();text.setOpaque(false);text.setLayout(new BoxLayout(text,BoxLayout.Y_AXIS));JLabel icon=new JLabel(UIManager.getIcon("FileView.fileIcon"));icon.setAlignmentX(.5f);JLabel label=new JLabel(main);label.setAlignmentX(.5f);label.setFont(label.getFont().deriveFont(Font.BOLD));JLabel help=new JLabel(sub);help.setAlignmentX(.5f);help.setForeground(new Color(126, 136, 151));text.add(icon);text.add(Box.createVerticalStrut(12));text.add(label);text.add(Box.createVerticalStrut(8));text.add(help);empty.add(text);canvas.add(empty);bindDrops(canvas);canvas.revalidate();canvas.repaint();}
    private void failed(Exception ex){busy.setVisible(false);showEmpty("暂时无法预览","可尝试外部打开或重新加载");message("读取失败",cause(ex));}
    private void message(String shortText,String detail){status.setText(shortText);status.setToolTipText(detail==null||detail.isEmpty()?shortText:detail);}
    private static String extension(File file){String n=file.getName();int i=n.lastIndexOf('.');return i<0?"":n.substring(i+1).toLowerCase(Locale.ROOT);}
    private static String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");}
    private static String cause(Exception e){Throwable t=e;while(t.getCause()!=null)t=t.getCause();return String.valueOf(t.getMessage());}
    private JComponent imagePreview(BufferedImage image){ImagePage page=new ImagePage(image);JScrollPane scroll=new JScrollPane(page);scroll.setBorder(BorderFactory.createEmptyBorder());JPanel panel=new JPanel(new BorderLayout());JPanel tools=new JPanel(new FlowLayout(FlowLayout.RIGHT,4,2));tools.setOpaque(false);JButton fit=button("适应宽度"),less=button("−"),more=button("+");tools.add(less);tools.add(fit);tools.add(more);fit.addActionListener(e->page.setZoom(0));less.addActionListener(e->page.setZoom(page.zoom==0?.8:page.zoom/1.2));more.addActionListener(e->page.setZoom(page.zoom==0?1.2:page.zoom*1.2));panel.add(tools,BorderLayout.NORTH);panel.add(scroll);return panel;}
    private static final class ImagePage extends JComponent implements Scrollable{
        private final BufferedImage image;private double zoom;
        ImagePage(BufferedImage image){this.image=image;setOpaque(true);setBackground(new Color(241, 243, 247));}
        void setZoom(double value){zoom=value==0?0:Math.max(.25,Math.min(3,value));revalidate();repaint();}
        private int imageWidth(){return zoom==0?Math.max(1,(getParent() instanceof JViewport?getParent().getWidth():600)-32):Math.max(1,(int)(image.getWidth()*zoom));}
        public Dimension getPreferredSize(){int w=imageWidth();return new Dimension(w+32,(int)(w*image.getHeight()/(double)image.getWidth())+32);}
        protected void paintComponent(Graphics g){super.paintComponent(g);int w=imageWidth(),h=(int)(w*image.getHeight()/(double)image.getWidth()),x=Math.max(16,(getWidth()-w)/2);Graphics2D draw=(Graphics2D)g.create();try{draw.setColor(new Color(215, 221, 231));draw.fillRect(x+3,19,w,h);draw.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);draw.drawImage(image,x,16,w,h,null);}finally{draw.dispose();}}
        public Dimension getPreferredScrollableViewportSize(){return new Dimension(600,420);}public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 24;}public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(24,r.height-24);}public boolean getScrollableTracksViewportWidth(){return zoom==0;}public boolean getScrollableTracksViewportHeight(){return false;}
    }
    private static final class MultilineEditor extends AbstractCellEditor implements TableCellEditor{private final JTextArea text=new JTextArea();MultilineEditor(){text.setLineWrap(true);text.setWrapStyleWord(true);text.setFont(UIManager.getFont("TextArea.font"));}public Object getCellEditorValue(){return text.getText();}public Component getTableCellEditorComponent(JTable t,Object value,boolean selected,int row,int col){text.setText(value==null?"":value.toString());return new JScrollPane(text);}}
    private static final class MultilineRenderer extends JTextArea implements TableCellRenderer{MultilineRenderer(){setLineWrap(true);setWrapStyleWord(true);setOpaque(true);setBorder(BorderFactory.createEmptyBorder(4,6,4,6));}public Component getTableCellRendererComponent(JTable table,Object value,boolean selected,boolean focus,int row,int col){setFont(table.getFont());setText(value==null?"":value.toString());setBackground(selected?table.getSelectionBackground():table.getBackground());setForeground(table.getForeground());return this;}}
}
