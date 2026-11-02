package com.company.aicoding.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import com.formdev.flatlaf.util.UIScale;

/** A compact, selectable SQL block embedded in the conversation. */
final class SqlMessageCard extends JPanel {
    private final JTextPane owner;
    private final int preferredHeight;
    SqlMessageCard(JTextPane owner, String sql, boolean pending) {
        super(new BorderLayout());
        this.owner = owner;
        setBackground(new Color(247,249,252));
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(219,226,235)),
                BorderFactory.createEmptyBorder(7,10,9,10)));
        JPanel header = new JPanel(new BorderLayout(12,0));
        header.setOpaque(false);
        JLabel title = new JLabel(pending ? "SQL · 本次使用语句（尚未执行）" : "SQL · 本次使用语句");
        title.setForeground(new Color(92,108,129));
        header.add(title, BorderLayout.CENTER);
        JButton copy = new JButton("复制");
        copy.setFocusable(false);
        copy.putClientProperty("JButton.buttonType", "roundRect");
        copy.setMargin(new Insets(2,8,2,8));
        copy.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sql),null);
            copy.setText("已复制");
            Timer reset = new Timer(1800, event -> copy.setText("复制"));
            reset.setRepeats(false); reset.start();
        });
        header.add(copy, BorderLayout.EAST);
        header.setBorder(BorderFactory.createEmptyBorder(0,0,6,0));
        add(header, BorderLayout.NORTH);
        FoldableCodePane code = new FoldableCodePane();
        code.setFont(new Font(Font.MONOSPACED, Font.PLAIN, UIScale.scale(12)));
        code.setSyntaxPath("query.sql"); code.setText(sql); code.setEditable(false);
        code.setBackground(getBackground()); code.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(code);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        add(scroll, BorderLayout.CENTER);
        preferredHeight = UIScale.scale(Math.min(210, 68 + Math.max(2,sql.split("\n",-1).length)*17));
        setAlignmentY(0.8f);
    }
    @Override public Dimension getPreferredSize() {
        double zoom = owner instanceof ConversationTextPane ? ((ConversationTextPane) owner).zoom : 1;
        int available = owner == null ? UIScale.scale(600) : owner.getWidth() - UIScale.scale(45);
        return new Dimension(Math.max(UIScale.scale(220), Math.min((int)(UIScale.scale(620)*zoom), available)), (int)(preferredHeight*zoom));
    }
    @Override public Dimension getMaximumSize() { return getPreferredSize(); }
}
