package com.company.aicoding.ui;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import com.formdev.flatlaf.util.UIScale;

/** Presentation only: never executes code or changes the model's response. */
final class MessageCodeBlock extends JPanel {
    final String source;
    private final JTextPane owner;
    private final int height;
    MessageCodeBlock(JTextPane owner,String language,String source) {
        super(new BorderLayout(0,UIScale.scale(6)));this.owner=owner;this.source=source;
        setBackground(new Color(247,249,252));setAlignmentY(.8f);
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(220,227,237)),
                BorderFactory.createEmptyBorder(UIScale.scale(8),UIScale.scale(10),UIScale.scale(10),UIScale.scale(10))));
        JPanel header=new JPanel(new BorderLayout());header.setOpaque(false);
        JLabel title=new JLabel(language.isEmpty()?"代码":language);title.setForeground(new Color(92,108,129));header.add(title,BorderLayout.CENTER);
        JButton copy=new JButton("复制");copy.setFocusable(false);copy.setMargin(new Insets(2,8,2,8));
        copy.putClientProperty("JButton.buttonType","roundRect");copy.addActionListener(e->{
            try {copyTo(Toolkit.getDefaultToolkit().getSystemClipboard());copy.setText("已复制");}
            catch(IllegalStateException ex){copy.setText("请重试");}
            Timer reset=new Timer(1600,event->copy.setText("复制"));reset.setRepeats(false);reset.start();
        });header.add(copy,BorderLayout.EAST);add(header,BorderLayout.NORTH);
        JTextPane code=new JTextPane();code.setEditable(false);code.setBackground(getBackground());
        code.setFont(new Font(Font.MONOSPACED,Font.PLAIN,UIScale.scale(12)));code.setText(source);code.setCaretPosition(0);
        CodeSyntax.apply(code.getStyledDocument(),source,language);
        JScrollPane scroll=new JScrollPane(code);scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(UIScale.scale(400),UIScale.scale(120)));add(scroll,BorderLayout.CENTER);
        height=UIScale.scale(Math.min(320,65+Math.max(2,source.split("\n",-1).length)*18));
    }
    public Dimension getPreferredSize(){
        double zoom=owner instanceof ConversationTextPane?((ConversationTextPane)owner).zoom:1;
        int available=owner==null?UIScale.scale(650):owner.getWidth()-UIScale.scale(30);
        return new Dimension(Math.max(100,Math.min((int)(UIScale.scale(760)*zoom),available)),(int)(height*zoom));
    }
    public Dimension getMaximumSize(){return getPreferredSize();}
    void copyTo(java.awt.datatransfer.Clipboard clipboard){clipboard.setContents(new StringSelection(source),null);}
    static Fence parse(String[] lines,int start){
        String marker=lines[start].trim();
        if(marker.length()<3||(marker.charAt(0)!='`'&&marker.charAt(0)!='~'))return null;
        char delimiter=marker.charAt(0);int count=0;while(count<marker.length()&&marker.charAt(count)==delimiter)count++;
        if(count<3)return null;
        String language=marker.substring(count).trim();
        if(language.indexOf(delimiter)>=0)return null;
        // Only the first info-string word is a language identifier, never a path to open.
        if(!language.isEmpty())language=language.split("\\s+",2)[0];
        StringBuilder source=new StringBuilder();int end=start;
        for(int i=start+1;i<lines.length;i++){
            String candidate=lines[i].trim();int close=0;while(close<candidate.length()&&candidate.charAt(close)==delimiter)close++;
            end=i;if(close>=count&&candidate.substring(close).trim().isEmpty())return new Fence(language,source.toString(),end);
            source.append(lines[i]);if(i<lines.length-1)source.append('\n');
        }
        return new Fence(language,source.toString(),end); // Streamed/unclosed fence remains copyable.
    }
    static final class Fence {
        final String language,source;final int end;
        Fence(String language,String source,int end){this.language=language;this.source=source;this.end=end;}
    }
}
