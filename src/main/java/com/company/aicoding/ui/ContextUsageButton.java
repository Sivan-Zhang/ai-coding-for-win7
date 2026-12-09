package com.company.aicoding.ui;

import com.company.aicoding.context.RequestContextManager.Usage;
import com.company.aicoding.context.RequestContextManager;
import com.formdev.flatlaf.util.UIScale;

import javax.swing.JButton;
import java.awt.*;
import java.awt.geom.Arc2D;

final class ContextUsageButton extends JButton {
    private double ratio;

    ContextUsageButton() {
        int size = UIScale.scale(30);
        setPreferredSize(new Dimension(size, size));
        setContentAreaFilled(false);
        setToolTipText("查看上下文用量");
        getAccessibleContext().setAccessibleName("上下文用量");
    }

    void setUsage(Usage usage) {
        ratio = Math.min(1, usage.used / (double)Math.max(1, usage.inputBudget));
        setToolTipText("上下文输入已用 " + Math.round(ratio * 100) + "% · 点击查看");
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int diameter = UIScale.scale(16);
            double x = (getWidth() - diameter) / 2.0;
            double y = (getHeight() - diameter) / 2.0;
            g.setStroke(new BasicStroke(UIScale.scale(2.5f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(163, 177, 195, 140));
            g.draw(new Arc2D.Double(x, y, diameter, diameter, 0, 360, Arc2D.OPEN));
            if (ratio > 0) {
                g.setColor(ratio * 100 >= RequestContextManager.AUTO_COMPACT_PERCENT
                        ? new Color(173, 100, 28) : new Color(62, 121, 198));
                g.draw(new Arc2D.Double(x, y, diameter, diameter, 90, -360 * ratio, Arc2D.OPEN));
            }
        } finally {
            g.dispose();
        }
    }
}
