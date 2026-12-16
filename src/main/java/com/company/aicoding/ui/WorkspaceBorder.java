package com.company.aicoding.ui;

import java.awt.*;
import javax.swing.border.AbstractBorder;
import com.formdev.flatlaf.util.UIScale;

/** One understated boundary shared by both workspaces and their composers. */
final class WorkspaceBorder extends AbstractBorder {
    static void paintSoftShadow(Graphics graphics, Rectangle bounds, int radius, int depth) {
        if (bounds.isEmpty()) return;
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int layer = depth; layer >= 1; layer--) {
                int spread = UIScale.scale(layer);
                g.setColor(new Color(32, 55, 84, depth <= 2 ? 4 + (depth - layer) * 3 : 1 + (depth - layer)));
                g.fillRoundRect(bounds.x - spread, bounds.y + spread - 1,
                        bounds.width + spread * 2, bounds.height, radius + spread, radius + spread);
            }
        } finally {
            g.dispose();
        }
    }

    public Insets getBorderInsets(Component c) { return new Insets(1, 1, 1, 1); }
    public Insets getBorderInsets(Component c, Insets insets) { insets.set(1, 1, 1, 1); return insets; }
    public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(224, 228, 234));
            int arc = UIScale.scale(12);
            g.drawRoundRect(x, y, width - 1, height - 1, arc, arc);
        } finally { g.dispose(); }
    }
}
