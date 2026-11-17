package com.company.aicoding.ui;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.UIScale;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;

/** Shared Java 8 compatible theme, also used by the release rendering checks. */
public final class WorkspaceTheme {
    private WorkspaceTheme() { }
    public static void install() {
        FlatLightLaf.setup();
        UIManager.put("defaultFont", new Font("Microsoft YaHei UI", Font.PLAIN, UIScale.scale(13)));
        UIManager.put("Button.arc", 12);
        UIManager.put("CheckBox.icon.selectedBackground", new Color(76, 105, 148));
        UIManager.put("CheckBox.icon.selectedBorderColor", new Color(76, 105, 148));
        UIManager.put("List.selectionBackground", new Color(222, 231, 244));
        UIManager.put("TextComponent.selectionBackground", new Color(222, 231, 244));
        UIManager.put("Component.arc", 10);
        UIManager.put("TextComponent.arc", 10);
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
        UIManager.put("TabbedPane.underlineColor", new Color(76, 105, 148));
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
        UIManager.put("Component.accentColor", new Color(76, 105, 148));
        UIManager.put("TitlePane.unifiedBackground", true);
    }
}
