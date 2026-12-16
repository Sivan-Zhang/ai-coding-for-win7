package com.company.aicoding.ui;

import com.formdev.flatlaf.util.UIScale;
import javax.swing.*;
import java.awt.*;

final class ConversationInputArea extends JTextArea {
    // A paint-only preview never enters the draft, undo history or send action.
    private JTextArea preview;

    void previewPreset(String prompt) {
        if (prompt == null && preview == null) return;
        if (prompt != null && preview == null) {
            preview = new JTextArea();
            preview.setEditable(false);
            preview.setLineWrap(true);
            preview.setWrapStyleWord(true);
            preview.setBorder(getBorder());
            preview.setForeground(new Color(78, 99, 131));
        }
        if (prompt == null) {
            if (preview.getDocument().getLength() == 0) return;
        }
        preview.setText(prompt);
        repaint();
    }

    @Override
    protected void processKeyEvent(java.awt.event.KeyEvent event) {
        previewPreset(null);
        super.processKeyEvent(event);
    }

    private boolean showHint = true;

    ConversationInputArea(int rows, int columns) {
        super(rows, columns);
        setFont(WorkspaceTheme.bodyFont());
        setForeground(new Color(30, 45, 68));
        int x = UIScale.scale(14), y = UIScale.scale(11);
        setBorder(BorderFactory.createEmptyBorder(y, x, y, x));
    }

    void setShowHint(boolean value) {
        if (showHint != value) {
            showHint = value;
            repaint();
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Object hints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
            if (hints instanceof java.util.Map) g.addRenderingHints((java.util.Map<?, ?>) hints);
            if (preview != null && preview.getDocument().getLength() > 0 && isEnabled() && isEditable()) {
                Rectangle view = getVisibleRect();
                preview.setBackground(getBackground());
                preview.setFont(getFont());
                preview.setSize(view.width, view.height);
                g.translate(view.x, view.y);
                preview.paint(g);
                return;
            }
            super.paintComponent(g);
            if (!showHint || getDocument().getLength() != 0) return;
            g.setFont(getFont());
            g.setColor(new Color(111, 124, 143));
            Insets in = getInsets();
            FontMetrics metrics = g.getFontMetrics();
            String hint = "今天想完成什么？粘贴图片或拖入文件开始。";
            if (metrics.stringWidth(hint) > getWidth() - in.left - in.right) {
                hint = "今天想完成什么？";
            }
            g.drawString(hint, in.left, in.top + metrics.getAscent());
        } finally {
            g.dispose();
        }
    }
}
