package com.company.aicoding.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/** Consistent, pixel-independent navigation glyphs; no dependency on emoji or system fonts. */
final class SidebarIcon implements Icon {
    private final int kind;
    SidebarIcon(int kind) { this.kind = kind; }
    public int getIconWidth() { return com.formdev.flatlaf.util.UIScale.scale(19); }
    public int getIconHeight() { return getIconWidth(); }
    public void paintIcon(Component c, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y);
            g.scale(getIconWidth() / 20d, getIconHeight() / 20d);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setStroke(new BasicStroke(1.25f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(c != null && !c.isEnabled() ? new Color(155, 163, 175) : new Color(75, 94, 121));
            if (kind == 0) { // New conversation: compose, rather than a document/emoji.
                Path2D p = new Path2D.Double();
                p.moveTo(10, 3); p.lineTo(5, 3); p.quadTo(2.5, 3, 2.5, 5.5);
                p.lineTo(2.5, 15); p.quadTo(2.5, 17.5, 5, 17.5);
                p.lineTo(14.5, 17.5); p.quadTo(17, 17.5, 17, 15); p.lineTo(17, 10);
                g.draw(p);
                p = new Path2D.Double(); p.moveTo(8, 12); p.lineTo(9, 8.7);
                p.lineTo(15.6, 2.1); p.quadTo(16.5, 1.2, 17.4, 2.1);
                p.lineTo(18, 2.7); p.quadTo(18.8, 3.6, 18, 4.4);
                p.lineTo(11.4, 11); p.closePath(); g.draw(p);
                g.draw(new Line2D.Double(14, 3.7, 16.3, 6));
            } else if (kind == 1 || kind == 4) {
                Path2D p = new Path2D.Double(); p.moveTo(2, 6); p.lineTo(2, 4.5);
                p.quadTo(2, 2.8, 3.7, 2.8); p.lineTo(7.2, 2.8);
                p.quadTo(8, 2.8, 8.6, 3.5); p.lineTo(10, 5); p.lineTo(16.3, 5);
                p.quadTo(18, 5, 18, 6.7); p.lineTo(18, 15.4);
                p.quadTo(18, 17.2, 16.2, 17.2); p.lineTo(3.8, 17.2);
                p.quadTo(2, 17.2, 2, 15.4); p.closePath();
                Color stroke = g.getColor();
                if (kind == 1) {
                    g.setColor(new Color(96, 130, 175, 22));
                    g.fill(p);
                    g.setColor(stroke);
                    g.draw(p);
                } else {
                    g.draw(new QuadCurve2D.Double(2, 15, 2, 17.2, 4, 17.2));
                    Path2D back = new Path2D.Double();
                    back.moveTo(2, 15); back.lineTo(2, 5);
                    back.quadTo(2, 3, 4, 3); back.lineTo(7, 3);
                    back.lineTo(9, 5); back.lineTo(15.5, 5);
                    back.quadTo(17.5, 5, 17.5, 7);
                    g.draw(back);
                    Path2D front = new Path2D.Double();
                    front.moveTo(4, 17.2); front.lineTo(15.5, 17.2);
                    front.quadTo(16.6, 17.2, 17, 16.2);
                    front.lineTo(19, 9.5); front.quadTo(19.4, 8.2, 18, 8.2);
                    front.lineTo(6, 8.2); front.quadTo(4.9, 8.2, 4.6, 9.3);
                    front.lineTo(2.5, 15.6); front.quadTo(2, 17.2, 4, 17.2);
                    front.closePath();
                    g.setColor(new Color(96, 130, 175, 26));
                    g.fill(front);
                    g.setColor(stroke);
                    g.draw(front);
                }
            } else if (kind == 2) { // Knowledge: bound notebook with bookmark.
                g.draw(new RoundRectangle2D.Double(3, 2.3, 14, 15.5, 3, 3));
                g.draw(new Line2D.Double(6.7, 2.5, 6.7, 17.5));
                Path2D p = new Path2D.Double(); p.moveTo(10, 2.5); p.lineTo(10, 8);
                p.lineTo(12, 6.6); p.lineTo(14, 8); p.lineTo(14, 2.5); g.draw(p);
                g.draw(new Line2D.Double(10, 12, 14, 12));
            } else { // Generic file, with a folded corner.
                Path2D p = new Path2D.Double(); p.moveTo(11.5, 2); p.lineTo(5, 2);
                p.quadTo(3.5, 2, 3.5, 3.5); p.lineTo(3.5, 16.5);
                p.quadTo(3.5, 18, 5, 18); p.lineTo(15, 18);
                p.quadTo(16.5, 18, 16.5, 16.5); p.lineTo(16.5, 7); p.closePath();
                g.draw(p); g.draw(new Line2D.Double(11.5, 2, 11.5, 7));
                g.draw(new Line2D.Double(11.5, 7, 16.5, 7));
                g.draw(new Line2D.Double(7, 11, 13, 11));
                g.draw(new Line2D.Double(7, 14, 11.5, 14));
            }
        } finally { g.dispose(); }
    }
}
