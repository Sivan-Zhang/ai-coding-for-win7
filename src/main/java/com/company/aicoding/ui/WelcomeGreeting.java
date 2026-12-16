package com.company.aicoding.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Properties;

final class WelcomeGreeting extends JLabel {
    private static final String[] TERMS = {
        "小寒", "大寒", "立春", "雨水", "惊蛰", "春分", "清明", "谷雨",
        "立夏", "小满", "芒种", "夏至", "小暑", "大暑", "立秋", "处暑",
        "白露", "秋分", "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"
    };
    private static final Properties DATES = loadDates();
    private static final String[][] PROMPTS = {
        {"今天想先处理哪份材料？", "一起理一理工作思路？"},
        {"从哪段代码开始？", "一起看看项目结构？"},
        {"今天想查哪些数据？", "从哪张表开始分析？"}
    };
    private final Timer timer = new Timer(110, event -> advance());
    private int mode, phrase, visibleLetters;
    private boolean idle;

    WelcomeGreeting() {
        super("你好，我是灵犀", CENTER);
        timer.setRepeats(false);
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) restart();
        });
    }

    private static Properties loadDates() {
        Properties dates = new Properties();
        try (InputStream stream = WelcomeGreeting.class.getResourceAsStream("/solar-terms.properties")) {
            if (stream != null) dates.load(stream);
        } catch (IOException ignored) {
            // Time-based greetings also work without the calendar resource.
        }
        return dates;
    }

    static String greeting(LocalDateTime now) {
        String days = DATES.getProperty(String.valueOf(now.getYear()));
        if (days != null) {
            String[] dates = days.split(",");
            int first = (now.getMonthValue() - 1) * 2;
            for (int i = first; i <= first + 1; i++) {
                if (String.valueOf(now.getDayOfMonth()).equals(dates[i])) return "今日" + TERMS[i] + "，灵犀问好";
            }
        }
        int hour = now.getHour();
        if (hour < 5) return "夜深了，注意休息";
        if (hour < 9) return "早上好，我是灵犀";
        if (hour < 12) return "上午好，我是灵犀";
        if (hour < 14) return "中午好，记得歇一歇";
        if (hour < 18) return "下午好，我是灵犀";
        return "晚上好，我是灵犀";
    }

    void updateState(int mode, boolean idle) {
        if (this.mode == mode && this.idle == idle) return;
        this.mode = mode;
        this.idle = idle;
        restart();
    }

    private void restart() {
        timer.stop();
        if (!isShowing()) return;
        if (!idle) {
            visibleLetters = getText().length();
            repaint();
            return;
        }
        phrase = 0;
        beginPhrase();
    }

    private void beginPhrase() {
        String[] lines = PROMPTS[mode];
        switch (phrase) {
            case 0: setText(greeting(LocalDateTime.now())); break;
            case 2: setText("你好，我是灵犀"); break;
            default: setText(lines[phrase / 2]);
        }
        visibleLetters = 0;
        advance();
    }

    private void advance() {
        if (!idle || !isShowing()) return;
        if (visibleLetters == getText().length()) {
            phrase = (phrase + 1) % 4;
            beginPhrase();
            return;
        }
        visibleLetters++;
        repaint();
        timer.setInitialDelay(visibleLetters == getText().length() ? 7500 : 110);
        timer.restart();
    }

    @Override protected void paintComponent(Graphics graphics) {
        if (visibleLetters >= getText().length()) {
            super.paintComponent(graphics);
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            FontMetrics metrics = g.getFontMetrics(getFont());
            int left = (getWidth() - metrics.stringWidth(getText())) / 2;
            int cursor = left + metrics.stringWidth(getText().substring(0, visibleLetters));
            g.clipRect(0, 0, cursor, getHeight());
            super.paintComponent(g);
            graphics.setColor(new Color(57, 102, 196));
            graphics.fillRect(cursor + 2, (getHeight() - metrics.getAscent()) / 2, 2, metrics.getAscent());
        } finally { g.dispose(); }
    }
}
