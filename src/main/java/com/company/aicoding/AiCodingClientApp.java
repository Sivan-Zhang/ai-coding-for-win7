package com.company.aicoding;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.ui.MainFrame;
import com.company.aicoding.ui.SplashWindow;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import com.formdev.flatlaf.util.UIScale;

public class AiCodingClientApp {
    public static void main(String[] args) {
        final AppConfig startupConfig = AppConfig.load();
        configureHighDpiScale(startupConfig.getUiScalePercent());
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                try {
                    com.formdev.flatlaf.FlatLightLaf.setup();
                    // A restrained light IDE palette that still renders correctly on Java 8 / Windows 7.
                    // FlatLaf scales its defaults, but an explicitly supplied Font is treated as
                    // an absolute pixel size. Scale it here as well so normal Swing controls and
                    // StyledDocument text use the same visual size on 125%/150%/175% displays.
                    UIManager.put("defaultFont", new Font("Microsoft YaHei UI", Font.PLAIN,
                            UIScale.scale(13)));
                    UIManager.put("Button.arc", 10);
                    UIManager.put("Component.arc", 10);
                    UIManager.put("TextComponent.arc", 10);
                    UIManager.put("CheckBox.arc", 5);
                    UIManager.put("ProgressBar.arc", 10);
                    UIManager.put("ScrollBar.width", 10);
                    UIManager.put("ScrollBar.thumbArc", 8);
                    UIManager.put("ScrollBar.trackArc", 8);
                    UIManager.put("Component.focusWidth", 1);
                    UIManager.put("Component.focusColor", new Color(147, 197, 253));
                    UIManager.put("TabbedPane.tabType", "card");
                    UIManager.put("TabbedPane.showTabSeparators", true);
                    UIManager.put("TitlePane.unifiedBackground", false);
                } catch (Exception ignored) {
                    try {
                        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                    } catch (Exception ignoredInner) {
                        // Keep Swing default look and feel when the system look and feel is unavailable.
                    }
                }

                MainFrame frame = new MainFrame(startupConfig);
                SplashWindow splash = SplashWindow.showOver(frame);
                frame.setVisible(true);
                if (splash != null) {
                    splash.closeAfter(SplashWindow.DISPLAY_MILLIS, null);
                }
            }
        });
    }

    /** Java 8 on Windows 7 does not consistently honor the system DPI setting. */
    private static void configureHighDpiScale(int configuredPercent) {
        if (System.getProperty("flatlaf.uiScale") != null || GraphicsEnvironment.isHeadless()) {
            return;
        }
        if (configuredPercent > 0) {
            System.setProperty("flatlaf.uiScale", String.valueOf(configuredPercent / 100.0d));
            return;
        }
        int width = Toolkit.getDefaultToolkit().getScreenSize().width;
        if (width >= 3200) {
            System.setProperty("flatlaf.uiScale", "1.50");
        } else if (width >= 2400) {
            System.setProperty("flatlaf.uiScale", "1.25");
        }
    }
}
