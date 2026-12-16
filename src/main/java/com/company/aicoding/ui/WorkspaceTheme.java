package com.company.aicoding.ui;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.UIScale;
import javax.swing.UIManager;
import javax.swing.Icon;
import java.awt.*;
import java.awt.Font;

/** Shared Java 8 compatible theme, also used by the release rendering checks. */
public final class WorkspaceTheme {
    static final Color SIDEBAR = new Color(246, 247, 250);

    static javax.swing.border.Border sidebarPadding() {
        return javax.swing.BorderFactory.createEmptyBorder(
                UIScale.scale(10), UIScale.scale(11), UIScale.scale(8), UIScale.scale(11));
    }

    // FlatLaf already applies display scaling to the installed theme font.
    static Font bodyFont() {
        return UIManager.getFont("Label.font").deriveFont(Font.PLAIN);
    }

 static Icon sectionChevron(final boolean closed) {
  return new Icon() {
   public int getIconWidth() { return UIScale.scale(10); }
   public int getIconHeight() { return getIconWidth(); }
   public void paintIcon(Component c, Graphics graphics, int x, int y) {
    Graphics2D g = (Graphics2D)graphics.create();
    try {
     g.translate(x + getIconWidth()/2.0, y + getIconHeight()/2.0);
     g.scale(getIconWidth()/10.0, getIconHeight()/10.0);
     if (closed) g.rotate(-Math.PI/2);
     g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
     g.setColor(new Color(105, 120, 139));
     g.setStroke(new BasicStroke(1.35f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
     g.drawPolyline(new int[]{-3,0,3},new int[]{-1,2,-1},3);
    } finally { g.dispose(); }
   }
  };
 }

    private WorkspaceTheme() { }
    public static void install() {
        FlatLightLaf.setup();
        UIManager.put("defaultFont", new Font("Microsoft YaHei UI", Font.PLAIN, UIScale.scale(13)));
        UIManager.put("Button.arc", 16);
        UIManager.put("Button.background", Color.WHITE);
        UIManager.put("Button.hoverBackground", new Color(239, 244, 255));
        UIManager.put("MenuItem.selectionBackground", new Color(229, 238, 255));
        UIManager.put("MenuItem.selectionForeground", new Color(28, 64, 133));
        UIManager.put("PopupMenu.borderCornerRadius", 10);
        UIManager.put("Panel.background", new Color(248, 250, 253));
        UIManager.put("CheckBox.icon.selectedBackground", new Color(46, 93, 198));
        UIManager.put("CheckBox.icon.selectedBorderColor", new Color(46, 93, 198));
        UIManager.put("List.selectionBackground", new Color(222, 231, 244));
        UIManager.put("TextComponent.selectionBackground", new Color(222, 231, 244));
        UIManager.put("Component.arc", 10);
        UIManager.put("TextComponent.arc", 14);
        UIManager.put("CheckBox.arc", 5);
        UIManager.put("ProgressBar.arc", 10);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.thumbArc", 8);
        UIManager.put("ScrollBar.trackArc", 8);
        UIManager.put("ScrollBar.track", Color.WHITE);
        UIManager.put("ScrollBar.thumb", new Color(211, 218, 226));
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.focusColor", new Color(145, 166, 197));
        UIManager.put("Component.borderColor", new Color(221, 226, 233));
        UIManager.put("TabbedPane.tabType", "underlined");
        UIManager.put("TabbedPane.showTabSeparators", false);
        UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
        UIManager.put("TabbedPane.underlineColor", new Color(46, 93, 198));
        UIManager.put("Table.alternateRowColor", new Color(245, 246, 248));
        UIManager.put("TableHeader.background", new Color(245, 246, 248));
        UIManager.put("Tree.selectionBackground", new Color(222, 232, 246));
        UIManager.put("Tree.selectionForeground", new Color(35, 40, 48));
        UIManager.put("Tree.closedIcon", new SidebarIcon(1));
        UIManager.put("Tree.openIcon", new SidebarIcon(4));
        UIManager.put("Tree.leafIcon", new SidebarIcon(3));
        UIManager.put("FileView.directoryIcon", new SidebarIcon(1));
        UIManager.put("FileView.fileIcon", new SidebarIcon(3));
        UIManager.put("ProgressBar.foreground", new Color(88, 116, 157));
        UIManager.put("Component.accentColor", new Color(46, 93, 198));
        UIManager.put("TitlePane.unifiedBackground", true);
    }
}
