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
        UIManager.put("Component.focusColor", new Color(147, 197, 253));
        UIManager.put("Component.borderColor", new Color(218, 224, 233));
        UIManager.put("TabbedPane.tabType", "underlined");
        UIManager.put("TabbedPane.showTabSeparators", false);
        UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
        UIManager.put("TabbedPane.underlineColor", new Color(37, 99, 235));
        UIManager.put("Table.alternateRowColor", new Color(248, 250, 252));
        UIManager.put("TableHeader.background", new Color(248, 250, 252));
        UIManager.put("Tree.selectionBackground", new Color(231, 239, 255));
        UIManager.put("Tree.selectionForeground", new Color(30, 41, 59));
        UIManager.put("TitlePane.unifiedBackground", true);
    }
}
