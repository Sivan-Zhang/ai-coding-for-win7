package com.company.aicoding.ui;

import com.company.aicoding.office.TextDocumentSession;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.jsoup.safety.*;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextScrollPane;
import javax.swing.*;
import javax.swing.event.*;
import java.awt.*;
import java.io.*;
import java.util.*;

/** Source is authoritative; rendering never rewrites Markdown/HTML. */
final class TextPreviewPane extends JPanel {
    final RSyntaxTextArea source=new RSyntaxTextArea();
    private final JEditorPane preview=new JEditorPane();
    private final JPanel content=new JPanel(new BorderLayout());
    private final JScrollPane reading=new JScrollPane(preview);
    private final RTextScrollPane editing=new RTextScrollPane(source);
    private final javax.swing.Timer debounce;
    private SwingWorker<String,Void> worker;private int version;private boolean closed;
    private final TextDocumentSession session;private final File root;private final boolean markdown;
    TextPreviewPane(TextDocumentSession session,File root,boolean writable,Runnable changed){
        super(new BorderLayout(0,6));this.session=session;this.root=root;markdown=session.file.getName().toLowerCase(Locale.ROOT).matches(".*\\.(md|markdown)$");
        JPanel bar=new JPanel(new FlowLayout(FlowLayout.LEFT,3,2));bar.setOpaque(false);ButtonGroup group=new ButtonGroup();
        for(String label:new String[]{"阅读","编辑","并排"}){JToggleButton b=new JToggleButton(label);b.putClientProperty("JButton.buttonType","toolBarButton");group.add(b);bar.add(b);b.addActionListener(e->layoutMode(label));if(label.equals("并排"))b.setSelected(true);}
        if(!markdown){JButton browser=new JButton("浏览器打开");browser.putClientProperty("JButton.buttonType","toolBarButton");bar.add(browser);browser.addActionListener(e->{if(dirty()){JOptionPane.showMessageDialog(this,"请先保存修改，再在浏览器中查看完整网页效果。");return;}try{Desktop.getDesktop().browse(session.file.toURI());}catch(Exception ex){JOptionPane.showMessageDialog(this,"无法打开浏览器："+ex.getMessage());}});}
        add(bar,BorderLayout.NORTH);add(content);source.setSyntaxEditingStyle(CodeSyntax.language(session.file.getName()));source.setCodeFoldingEnabled(true);source.setTabSize(2);source.setFont(UIManager.getFont("TextArea.font").deriveFont(Font.PLAIN));source.setEditable(writable);source.setText(session.original);source.setCaretPosition(0);source.discardAllEdits();
        source.getInputMap().put(KeyStroke.getKeyStroke("control S"),"saveDocument");source.getActionMap().put("saveDocument",new AbstractAction(){public void actionPerformed(java.awt.event.ActionEvent e){for(Container p=getParent();p!=null;p=p.getParent())if(p instanceof OfficePreviewPanel){((OfficePreviewPanel)p).saveDocument();break;}}});
        preview.setContentType("text/html");preview.setEditable(false);preview.setBackground(Color.WHITE);preview.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,true);preview.setFont(UIManager.getFont("TextArea.font"));reading.setBorder(BorderFactory.createEmptyBorder());reading.setMinimumSize(new Dimension(80,50));editing.setMinimumSize(new Dimension(80,50));
        debounce=new javax.swing.Timer(400,e->refresh());debounce.setRepeats(false);source.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){update();}public void removeUpdate(DocumentEvent e){update();}public void changedUpdate(DocumentEvent e){}private void update(){changed.run();debounce.restart();}});
        JLabel hint=new JLabel(markdown?"Markdown · 标题、列表、代码块、表格 · 修改后实时预览":"HTML基础静态预览 · 完整CSS/JavaScript请在浏览器中查看");hint.setForeground(new Color(100,116,139));hint.setToolTipText(hint.getText());add(hint,BorderLayout.SOUTH);layoutMode("并排");refresh();
    }
    private void layoutMode(String mode){content.removeAll();if(mode.equals("阅读"))content.add(reading);else if(mode.equals("编辑"))content.add(editing);else{JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,editing,reading);split.setResizeWeight(.48);split.setDividerLocation(.48);split.setBorder(BorderFactory.createEmptyBorder());content.add(split);}content.revalidate();content.repaint();}
    String text(){return source.getText();}boolean dirty(){return session.dirty(text());}
    void setSaving(boolean saving){source.setEditable(!saving);}
    void disposePreview(){closed=true;debounce.stop();if(worker!=null)worker.cancel(true);}
    private void refresh(){if(closed)return;final int id=++version;final String text=text();if(worker!=null)worker.cancel(true);worker=new SwingWorker<String,Void>(){protected String doInBackground(){return render(text,markdown,session.file,root);}protected void done(){if(closed||id!=version)return;try{Point scroll=reading.getViewport().getViewPosition();preview.setText(get());SwingUtilities.invokeLater(()->{if(!closed&&id==version)reading.getViewport().setViewPosition(scroll);});}catch(Exception ex){preview.setText("<html>无法生成预览，请查看源码。</html>");}}};worker.execute();}
    static String render(String source,boolean markdown,File file,File root){
        boolean truncated=source.length()>500000;String value=truncated?source.substring(0,500000):source;
        if(markdown){java.util.List<org.commonmark.Extension> extensions=Collections.<org.commonmark.Extension>singletonList(TablesExtension.create());value=HtmlRenderer.builder().extensions(extensions).escapeHtml(true).sanitizeUrls(true).build().render(Parser.builder().extensions(extensions).build().parse(value));}
        Document original=Jsoup.parse(value);StringBuilder css=new StringBuilder();for(Element style:original.select("style")){String content=style.data();if(!content.matches("(?is).*(url\\s*\\(|expression\\s*\\(|@|\\\\|<).*"))css.append(content);}
        original.select("script,style,link,iframe,object,embed,form,base,svg,video,audio,meta").remove();
        Safelist allowed=Safelist.relaxed().addTags("div","span","section","article","header","footer","main").addAttributes(":all","style").addAttributes("td","colspan","rowspan").addAttributes("th","colspan","rowspan").addProtocols("img","src","file");
        for(Element element:original.getAllElements()){
            String style=element.attr("style");if(style.matches("(?is).*(url\\s*\\(|expression\\s*\\(|@|\\\\).*"))element.removeAttr("style");
            if(element.tagName().equals("img")){try{String src=element.attr("src");java.net.URI uri=new java.net.URI(src);File image=uri.isAbsolute()?new File(uri):new File(file.getParentFile(),src);File scope=root==null?file.getParentFile():root;if(!image.getCanonicalFile().toPath().startsWith(scope.getCanonicalFile().toPath())||!image.isFile()||image.length()>10L*1024*1024||!image.getName().toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g|gif|bmp)$")){element.remove();continue;}element.attr("src",image.getCanonicalFile().toURI().toString());element.attr("width",element.hasAttr("width")?element.attr("width"):"400");}catch(Exception ex){element.remove();}}
        }
        Document clean=new Cleaner(allowed).clean(original);for(Element table:clean.select("table")){table.attr("cellspacing","0");table.attr("cellpadding","6");table.attr("border","1");}
        return "<html><head><style>body{font-family:Microsoft YaHei;color:#243247;margin:20px;}h1{font-size:24px;}h2{font-size:20px;}p{margin-top:7px;margin-bottom:10px;}pre{background:#f2f5fa;padding:10px;}code{font-family:monospace;color:#265a8e;}th{background:#edf2fa;}blockquote{color:#64748b;margin-left:15px;}"+css+"</style></head><body>"+(truncated?"<p>预览仅展示前500000字符；保存保留全部源码。</p>":"")+clean.body().html()+"</body></html>";
    }
}
