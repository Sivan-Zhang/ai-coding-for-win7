package com.company.aicoding.ui;

import com.formdev.flatlaf.util.UIScale;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;

/**
 * Opening view rendered over the real application window, so the transition to the workspace
 * stays visually continuous on Java 8 and Windows 7.
 */
public final class SplashWindow {
    // The bundled opening GIF is one complete 2.88 second sequence.
    public static final int DISPLAY_MILLIS = 2880;
    private static final Color HEADER_COLOR = new Color(30, 41, 59);
    private static final Color PAGE_COLOR = new Color(241, 245, 249);

    private final JPanel overlay;

    private SplashWindow(JPanel overlay) {
        this.overlay = overlay;
    }

    public static SplashWindow showOver(JFrame owner) {
        JPanel overlay = new JPanel(new BorderLayout());
        overlay.setOpaque(true);
        overlay.setBackground(PAGE_COLOR);
        overlay.add(buildHeader(), BorderLayout.NORTH);
        overlay.add(buildCenter(), BorderLayout.CENTER);
        overlay.add(buildFooter(), BorderLayout.SOUTH);
        owner.setGlassPane(overlay);
        overlay.setVisible(true);
        return new SplashWindow(overlay);
    }

    private static JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setBackground(HEADER_COLOR);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(51, 65, 85)),
                BorderFactory.createEmptyBorder(13, 22, 13, 22)));
        JPanel names = new JPanel(new BorderLayout(0, 1));
        names.setOpaque(false);
        JLabel title = new JLabel("AI Coding for Win7");
        title.setFont(title.getFont().deriveFont(Font.BOLD, (float) UIScale.scale(18)));
        title.setForeground(Color.WHITE);
        JLabel subtitle = new JLabel("LOCAL AI WORKSPACE");
        subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, (float) UIScale.scale(10)));
        subtitle.setForeground(new Color(148, 163, 184));
        names.add(title, BorderLayout.NORTH);
        names.add(subtitle, BorderLayout.SOUTH);
        header.add(names, BorderLayout.CENTER);
        return header;
    }

    private static JPanel buildCenter() {
        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(true);
        center.setBackground(PAGE_COLOR);
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.weightx = 1.0d;
        constraints.weighty = 1.0d;
        JLabel message = new JLabel("Local AI coding and database workspace");
        message.setFont(message.getFont().deriveFont(Font.PLAIN, (float) UIScale.scale(16)));
        message.setForeground(new Color(71, 85, 105));
        center.add(message, constraints);
        return center;
    }

    private static JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setBackground(Color.WHITE);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(226, 232, 240)),
                BorderFactory.createEmptyBorder(10, 22, 11, 22)));
        JLabel label = new JLabel("正在加载 AI Coding for Win7 工作区…");
        label.setForeground(new Color(71, 85, 105));
        JProgressBar progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setPreferredSize(new Dimension(UIScale.scale(250), UIScale.scale(9)));
        footer.add(label, BorderLayout.WEST);
        footer.add(progressBar, BorderLayout.EAST);
        return footer;
    }

    public void closeAfter(int delayMillis, final Runnable afterClose) {
        Timer timer = new Timer(Math.max(0, delayMillis), null);
        timer.setRepeats(false);
        timer.addActionListener(e -> {
            overlay.setVisible(false);
            if (afterClose != null) {
                afterClose.run();
            }
        });
        timer.start();
    }

}
