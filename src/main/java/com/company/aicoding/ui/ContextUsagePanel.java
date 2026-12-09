package com.company.aicoding.ui;

import com.company.aicoding.context.RequestContextManager;
import com.company.aicoding.context.RequestContextManager.Usage;
import com.formdev.flatlaf.util.UIScale;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

final class ContextUsagePanel extends JPanel {
    ContextUsagePanel(Usage usage, int history, int draft, JButton compact) {
        super(new BorderLayout(0, UIScale.scale(10)));
        setBorder(BorderFactory.createEmptyBorder(UIScale.scale(13), UIScale.scale(14),
                UIScale.scale(11), UIScale.scale(14)));
        Color foreground = UIManager.getColor("Label.foreground");
        Color muted = UIManager.getColor("Label.disabledForeground");
        Color accent = new Color(42, 103, 184);
        int percent = (int)Math.min(100, Math.round(100d * usage.used / Math.max(1, usage.inputBudget)));

        JPanel top = stack();
        JLabel title = label("上下文用量", 16, true, foreground);
        JLabel rate = label(percent + "%", 16, true, foreground);
        top.add(row(title, rate));
        top.add(Box.createVerticalStrut(UIScale.scale(5)));
        String source = usage.submitted ? (usage.exact ? "最近请求 · 分词计数" : "最近请求 · 估算") : "历史与草稿 · 估算";
        JLabel caption = label(source, 12, false, muted);
        if (!usage.submitted) caption.setToolTipText("发送后计入系统提示、工具和参考资料");
        top.add(caption);
        top.add(Box.createVerticalStrut(UIScale.scale(8)));
        JPanel meter = new JPanel() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int arc = getHeight();
                    g.setColor(new Color(125, 150, 185, 55));
                    g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), arc, arc, arc));
                    g.setColor(percent >= RequestContextManager.AUTO_COMPACT_PERCENT ? new Color(184, 118, 38) : accent);
                    g.fill(new RoundRectangle2D.Double(0, 0, getWidth() * percent / 100d, arc, arc, arc));
                } finally {
                    g.dispose();
                }
            }
        };
        meter.setOpaque(false);
        meter.setPreferredSize(new Dimension(UIScale.scale(272), UIScale.scale(7)));
        meter.setMaximumSize(new Dimension(Integer.MAX_VALUE, UIScale.scale(7)));
        top.add(meter);
        top.add(Box.createVerticalStrut(UIScale.scale(7)));
        top.add(row(label(String.format("已用 %,d", usage.used), 12, true, foreground),
                label(String.format("剩余 %,d Token", Math.max(0, usage.inputBudget - usage.used)), 12, false, foreground)));
        add(top, BorderLayout.NORTH);

        JPanel details = stack();
        details.add(new JSeparator());
        details.add(Box.createVerticalStrut(UIScale.scale(6)));
        details.add(detail("输入预算", usage.inputBudget, foreground, muted));
        details.add(detail("历史与草稿估算", history + draft, foreground, muted));
        details.add(detail("输出预留", usage.output, foreground, muted));
        details.add(detail("安全余量", usage.margin, foreground, muted));
        if (usage.before > usage.used) {
            details.add(Box.createVerticalStrut(UIScale.scale(6)));
            details.add(label(String.format("最近请求已自动压缩 %,d → %,d Token", usage.before, usage.used), 11, false, muted));
        }
        add(details, BorderLayout.CENTER);
        compact.putClientProperty("JButton.buttonType", "roundRect");
        JPanel footer = row(label("达到 " + RequestContextManager.AUTO_COMPACT_PERCENT + "% 自动尝试压缩", 11, false, muted), compact);
        add(footer, BorderLayout.SOUTH);
    }

    private static JPanel stack() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    private static JPanel row(JComponent left, JComponent right) {
        JPanel panel = new JPanel(new BorderLayout(UIScale.scale(12), 0));
        panel.setOpaque(false);
        panel.add(left, BorderLayout.WEST);
        panel.add(right, BorderLayout.EAST);
        return panel;
    }

    private static JPanel detail(String name, int value, Color foreground, Color muted) {
        JPanel detail = row(label(name, 12, false, muted), label(String.format("%,d", value), 12, false, foreground));
        detail.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(2), 0, UIScale.scale(2), 0));
        return detail;
    }

    private static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, (float)UIScale.scale(size)));
        label.setForeground(color);
        return label;
    }
}
