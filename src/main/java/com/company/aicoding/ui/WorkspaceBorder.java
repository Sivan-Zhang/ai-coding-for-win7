package com.company.aicoding.ui;

import java.awt.*;
import javax.swing.border.AbstractBorder;
import com.formdev.flatlaf.util.UIScale;

/** One understated boundary shared by both workspaces and their composers. */
final class WorkspaceBorder extends AbstractBorder {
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
