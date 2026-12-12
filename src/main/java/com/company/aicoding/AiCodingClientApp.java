package com.company.aicoding;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.ui.MainFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;


public class AiCodingClientApp {
    public static void main(String[] args) {
        try{if(!SingleInstance.acquire())return;}catch(java.io.IOException ex){javax.swing.JOptionPane.showMessageDialog(null,ex.getMessage(),"东曜·灵犀",javax.swing.JOptionPane.ERROR_MESSAGE);return;}
        final AppConfig startupConfig = AppConfig.load();
        Thread pythonCheck=new Thread(()->com.company.aicoding.agent.PythonHealthCheck.report(false),"python-environment-check");
        pythonCheck.setDaemon(true);pythonCheck.start();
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
                SingleInstance.attach(frame);
                frame.resumeEmployeeLogin();
                frame.setVisible(true);
                com.company.aicoding.ui.KnowledgeIndex.startBackgroundUpdates();
                com.company.aicoding.ui.ScreenshotHotkey.initialize(com.company.aicoding.ui.MainFrame::captureScreenshot);
                com.company.aicoding.update.UpdateController.start(frame);
            }
        });
    }

    private static void configureHighDpiScale(int configuredPercent) {
        if (System.getProperty("flatlaf.uiScale") != null || GraphicsEnvironment.isHeadless()) return;
        if (configuredPercent > 0) {
            System.setProperty("flatlaf.uiScale", String.valueOf(configuredPercent / 100.0));
            return;
        }

        GraphicsConfiguration screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration();
        Toolkit toolkit = Toolkit.getDefaultToolkit();
        Rectangle bounds = screen.getBounds();
        Insets insets = toolkit.getScreenInsets(screen);
        double nativeScale = Math.max(1, screen.getDefaultTransform().getScaleX());
        double scale = automaticScale(toolkit.getScreenResolution(), nativeScale,
                bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom);
        System.setProperty("flatlaf.uiScale.allowScaleDown", "true");
        System.setProperty("flatlaf.uiScale", String.valueOf(scale));
    }

    static double automaticScale(int dpi, double nativeScale, int availableWidth, int availableHeight) {
        double dpiScale = Math.max(1, dpi / 96.0 / nativeScale);
        double fit = Math.min((availableWidth - 24) / 1120.0, (availableHeight - 24) / 740.0);
        return Math.max(0.75, Math.floor(Math.min(dpiScale, fit) * 4.0) / 4.0);
    }
}