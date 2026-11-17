package com.company.aicoding.ui;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.JTextPane;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.Point;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A lightweight Java 8 code pane with line numbers and brace-block folding. */
public final class FoldableCodePane extends JTextPane {
    private static final Color GUTTER_BACKGROUND = new Color(248, 250, 252);
    private static final Color GUTTER_TEXT = new Color(100, 116, 139);
    private static final Color DEFAULT_TEXT = new Color(30, 41, 59);
    private String sourceText = "";
    private final List<FoldRange> ranges = new ArrayList<FoldRange>();
    private final Set<Integer> collapsedStarts = new HashSet<Integer>();
    private final List<Integer> visibleSourceLines = new ArrayList<Integer>();
    private final List<Runnable> foldingListeners = new ArrayList<Runnable>();
    private boolean rendering;
    private String syntaxPath = "";
    private boolean diffMode;
    private float zoomBaseSize;private double codeZoom=1;
    public void setDiffMode(boolean diff){diffMode=diff;if(highlightTimer!=null)highlightTimer.restart();}
    public void zoomBy(int steps){if(zoomBaseSize==0)zoomBaseSize=getFont().getSize2D();codeZoom=Math.max(.6,Math.min(2.5,codeZoom+steps*.1));setFont(getFont().deriveFont((float)(zoomBaseSize*codeZoom)));applySyntaxHighlighting();fireFoldingChanged();revalidate();repaint();}

    private final javax.swing.Timer highlightTimer = new javax.swing.Timer(180, e -> applySyntaxHighlighting());

    public void setSyntaxPath(String path) {
        syntaxPath = path == null ? "" : path;
        if(highlightTimer!=null)highlightTimer.restart();
    }

    public FoldableCodePane() {
        highlightTimer.setRepeats(false);
        setContentType("text/plain");
        setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        setMargin(new Insets(8, 10, 8, 10));
        setToolTipText("Ctrl + 滚轮：缩放代码与行号");
        addMouseWheelListener(e->{if(e.isControlDown()){e.consume();zoomBy(-e.getWheelRotation());}else{JScrollPane scroll=(JScrollPane)SwingUtilities.getAncestorOfClass(JScrollPane.class,this);if(scroll!=null)scroll.dispatchEvent(SwingUtilities.convertMouseEvent(this,e,scroll));}});
        getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                captureUserEdit();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                captureUserEdit();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // Styling changes do not change source text.
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                // Editing always happens against the complete source; a folded view is read-only
                // until focus enters the text itself, so no hidden text can be accidentally lost.
                if (isEditable() && !collapsedStarts.isEmpty()) {
                    expandAll();
                }
            }
        });
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                // A gutter click does not move focus away from this editor.  Expand before
                // the next key action so backspace, paste and typing always touch real source.
                if (isEditable() && !collapsedStarts.isEmpty()) {
                    expandAll();
                }
            }
        });
    }

    @Override
    public void setText(String value) {
        setCodeText(value);
    }

    public void setCodeText(String value) {
        sourceText = value == null ? "" : value;
        collapsedStarts.clear();
        parseRanges();
        render();
    }

    @Override
    public void replaceSelection(String content) {
        if (isEditable() && !collapsedStarts.isEmpty()) {
            expandAll();
        }
        super.replaceSelection(content);
    }

    public String getSourceText() {
        return sourceText;
    }

    /** Re-detects foldable blocks after a styled document (such as a diff) is written directly. */
    public void refreshFolds() {
        highlightTimer.restart();
        if (!rendering) {
            sourceText = super.getText();
        }
        collapsedStarts.clear();
        parseRanges();
        visibleSourceLines.clear();
        String[] lines = sourceText.split("\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            visibleSourceLines.add(Integer.valueOf(i));
        }
        fireFoldingChanged();
    }

    public void expandAll() {
        if (collapsedStarts.isEmpty()) {
            return;
        }
        collapsedStarts.clear();
        render();
    }

    public void addFoldingListener(Runnable listener) {
        if (listener != null) {
            foldingListeners.add(listener);
        }
    }

    public JScrollPane createScrollPane() {
        final JScrollPane scrollPane = new JScrollPane(this);
        final CodeGutter gutter = new CodeGutter();
        Runnable refresh = new Runnable() {
            @Override
            public void run() {
                gutter.setFont(FoldableCodePane.this.getFont());
                gutter.revalidate();
                gutter.repaint();
            }
        };
        addFoldingListener(refresh);
        gutter.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getX() > gutter.getFoldMarkerWidth()) {
                    return;
                }
                final Point previousPosition = scrollPane.getViewport().getViewPosition();
                int lineHeight = Math.max(1, gutter.getFontMetrics(gutter.getFont()).getHeight());
                int displayLine = (e.getY() - getMargin().top) / lineHeight;
                toggleVisibleLine(displayLine);
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        scrollPane.getViewport().setViewPosition(previousPosition);
                    }
                });
            }
        });
        refresh.run();
        scrollPane.setRowHeaderView(gutter);
        return scrollPane;
    }

    private void captureUserEdit() {
        if (rendering) {
            return;
        }
        sourceText = super.getText();
        highlightTimer.restart();
        collapsedStarts.clear();
        parseRanges();
        visibleSourceLines.clear();
        String[] lines = sourceText.split("\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            visibleSourceLines.add(Integer.valueOf(i));
        }
        fireFoldingChanged();
    }

    private void parseRanges() {
        ranges.clear();
        String[] lines = sourceText.split("\\n", -1);
        Deque<Integer> starts = new ArrayDeque<Integer>();
        for (int line = 0; line < lines.length; line++) {
            String value = lines[line];
            boolean inSingleQuote = false;
            boolean inDoubleQuote = false;
            boolean escaped = false;
            for (int i = 0; i < value.length(); i++) {
                char ch = value.charAt(i);
                if (escaped) {
                    escaped = false;
                    continue;
                }
                if (ch == '\\') {
                    escaped = true;
                    continue;
                }
                if (ch == '\'' && !inDoubleQuote) {
                    inSingleQuote = !inSingleQuote;
                    continue;
                }
                if (ch == '"' && !inSingleQuote) {
                    inDoubleQuote = !inDoubleQuote;
                    continue;
                }
                if (inSingleQuote || inDoubleQuote) {
                    continue;
                }
                if (ch == '{') {
                    starts.push(Integer.valueOf(line));
                } else if (ch == '}' && !starts.isEmpty()) {
                    int start = starts.pop().intValue();
                    if (line > start) {
                        ranges.add(new FoldRange(start, line));
                    }
                }
            }
        }
        Collections.sort(ranges, new Comparator<FoldRange>() {
            @Override
            public int compare(FoldRange left, FoldRange right) {
                return left.start - right.start;
            }
        });
    }

    private void toggleVisibleLine(int visibleLine) {
        if (visibleLine < 0 || visibleLine >= visibleSourceLines.size()) {
            return;
        }
        int sourceLine = visibleSourceLines.get(visibleLine).intValue();
        FoldRange range = rangeStartingAt(sourceLine);
        if (range == null) {
            return;
        }
        if (collapsedStarts.contains(Integer.valueOf(range.start))) {
            collapsedStarts.remove(Integer.valueOf(range.start));
        } else {
            collapsedStarts.add(Integer.valueOf(range.start));
        }
        render();
    }

    private FoldRange rangeStartingAt(int sourceLine) {
        for (FoldRange range : ranges) {
            if (range.start == sourceLine) {
                return range;
            }
        }
        return null;
    }

    private void render() {
        int previousCaret = getCaretPosition();
        String[] lines = sourceText.split("\\n", -1);
        StringBuilder display = new StringBuilder();
        visibleSourceLines.clear();
        for (int line = 0; line < lines.length;) {
            FoldRange range = rangeStartingAt(line);
            if (range != null && collapsedStarts.contains(Integer.valueOf(range.start))) {
                appendDisplayLine(display, lines[line], line);
                int hiddenLines = Math.max(0, range.end - range.start - 1);
                appendDisplayLine(display, "    … 已折叠 " + hiddenLines + " 行 …", range.start);
                appendDisplayLine(display, lines[range.end], range.end);
                line = range.end + 1;
            } else {
                appendDisplayLine(display, lines[line], line);
                line++;
            }
        }
        rendering = true;
        try {
            super.setText(display.toString());
            applySyntaxHighlighting();
            setCaretPosition(Math.min(previousCaret, getDocument().getLength()));
        } finally {
            rendering = false;
        }
        fireFoldingChanged();
    }

    private void appendDisplayLine(StringBuilder display, String line, int sourceLine) {
        if (display.length() > 0) {
            display.append('\n');
        }
        display.append(line);
        visibleSourceLines.add(Integer.valueOf(sourceLine));
    }

    private void applySyntaxHighlighting() {
        StyledDocument document = getStyledDocument();
        String text = super.getText();
        document.setCharacterAttributes(0, text.length(), style(DEFAULT_TEXT, false, false, null), true);
        if(collapsedStarts.isEmpty())CodeSyntax.apply(document,text,syntaxPath,diffMode);
        else {
            // Lex complete source first: hidden comment/string boundaries still affect following lines.
            javax.swing.text.DefaultStyledDocument full=new javax.swing.text.DefaultStyledDocument();
            try{full.insertString(0,sourceText,null);CodeSyntax.apply(full,sourceText,syntaxPath,diffMode);String[] sourceLines=sourceText.split("\\n",-1),displayLines=text.split("\\n",-1);int[] starts=new int[sourceLines.length];for(int i=1;i<starts.length;i++)starts[i]=starts[i-1]+sourceLines[i-1].length()+1;int displayOffset=0;
                for(int i=0;i<displayLines.length&&i<visibleSourceLines.size();i++){String line=displayLines[i];int sourceLine=visibleSourceLines.get(i);if(!line.contains("… 已折叠 ")&&sourceLine<starts.length){int sourceOffset=starts[sourceLine],end=sourceOffset+Math.min(line.length(),sourceLines[sourceLine].length());while(sourceOffset<end){javax.swing.text.Element run=full.getCharacterElement(sourceOffset);int count=Math.min(end,run.getEndOffset())-sourceOffset;SimpleAttributeSet ink=new SimpleAttributeSet();StyleConstants.setForeground(ink,StyleConstants.getForeground(run.getAttributes()));document.setCharacterAttributes(displayOffset+sourceOffset-starts[sourceLine],count,ink,false);sourceOffset+=count;}}displayOffset+=line.length()+1;}
            }catch(javax.swing.text.BadLocationException ignored){}
        }
        applyDiffColors(document, text);
    }

    private SimpleAttributeSet style(Color foreground, boolean bold, boolean italic, Color background) {
        SimpleAttributeSet attributes = new SimpleAttributeSet();
        StyleConstants.setForeground(attributes, foreground);
        StyleConstants.setBold(attributes, bold);
        StyleConstants.setItalic(attributes, italic);
        if (background != null) {
            StyleConstants.setBackground(attributes, background);
        }
        return attributes;
    }

    private void applyDiffColors(StyledDocument document, String text) {
        if(!diffMode)return;
        int offset = 0;
        String[] lines = text.split("\\n", -1);
        for (String line : lines) {
            if (line.matches("^\\s*\\d+\\s{2}[-+]\\s.*")) {
                boolean inserted = line.indexOf("  + ") >= 0;
                SimpleAttributeSet background = new SimpleAttributeSet();
                StyleConstants.setBackground(background, inserted ? new Color(229, 243, 230) : new Color(252, 232, 232));
                document.setCharacterAttributes(offset, line.length(), background, false);
            }
            offset += line.length() + 1;
        }
    }

    private void fireFoldingChanged() {
        for (Runnable listener : new ArrayList<Runnable>(foldingListeners)) {
            listener.run();
        }
    }

    private final class CodeGutter extends JComponent {
        private CodeGutter() {
            setFont(FoldableCodePane.this.getFont());
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setOpaque(true);
        }

        private int getFoldMarkerWidth() {
            return 24;
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics metrics = getFontMetrics(getFont());
            int digits = Math.max(2, String.valueOf(Math.max(1, sourceText.split("\\n", -1).length)).length());
            int height = FoldableCodePane.this.getMargin().top + Math.max(1, visibleSourceLines.size()) * metrics.getHeight()
                    + FoldableCodePane.this.getMargin().bottom;
            return new Dimension(getFoldMarkerWidth() + metrics.stringWidth(repeat('9', digits)) + 12, height);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            graphics.setColor(GUTTER_BACKGROUND);
            graphics.fillRect(0, 0, getWidth(), getHeight());
            FontMetrics metrics = graphics.getFontMetrics(getFont());
            int baseline = FoldableCodePane.this.getMargin().top + metrics.getAscent();
            for (int displayLine = 0; displayLine < visibleSourceLines.size(); displayLine++) {
                int sourceLine = visibleSourceLines.get(displayLine).intValue();
                FoldRange range = rangeStartingAt(sourceLine);
                if (range != null) {
                    graphics.setColor(new Color(71, 85, 105));
                    graphics.drawString(collapsedStarts.contains(Integer.valueOf(sourceLine)) ? "▶" : "▼", 6, baseline);
                }
                String number = String.valueOf(sourceLine + 1);
                graphics.setColor(GUTTER_TEXT);
                graphics.drawString(number, getWidth() - 6 - metrics.stringWidth(number), baseline);
                baseline += metrics.getHeight();
            }
        }
    }

    private String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            result.append(value);
        }
        return result.toString();
    }

    private static final class FoldRange {
        private final int start;
        private final int end;

        private FoldRange(int start, int end) {
            this.start = start;
            this.end = end;
        }
    }
}
