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
                    com.company.aicoding.ui.WorkspaceTheme.install();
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
