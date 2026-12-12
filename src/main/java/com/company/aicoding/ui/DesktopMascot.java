package com.company.aicoding.ui;

import com.company.aicoding.ai.OpenAiCompatibleClient;
import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLaf;
import com.company.aicoding.config.AppConfig;
import com.company.aicoding.session.ConversationMessage;
import com.company.aicoding.session.ConversationRecord;
import com.company.aicoding.session.ProjectRecord;
import com.company.aicoding.session.ProjectStore;
import java.io.IOException;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;

import java.util.function.Supplier;
import java.util.prefs.Preferences;

final class DesktopMascot {
    private static DesktopMascot instance;
    private final Supplier<AppConfig> config;
    private final Preferences growth = Preferences.userNodeForPackage(DesktopMascot.class);
    private final JWindow pet = new JWindow();
    private final ConversationTextPane transcript = new ConversationTextPane();
    private final JTextField input = new JTextField();
    private final StringBuilder context = new StringBuilder();
    private final ProjectStore history = new ProjectStore();
    private ProjectRecord personalProject;
    private ConversationRecord personalConversation;
    private ConversationMessage pendingReply;
    private JButton newConversation;
    private JButton sendButton;
    private SwingWorker<String, Void> replyWorker;
    private OpenAiCompatibleClient replyClient;
    private JDialog chat;
    private boolean thinking, busy, dragPreview, shownForMinimize;
    private long lastActive;
    private long idleSince = System.currentTimeMillis();
    private int bubbleId;
    private Point grab;
    private long sampleTime;
    private int sampleY;
    private double velocity;
    private Timer flight;
    private final Timer animate = new Timer(70, e -> pet.repaint());

    private static DesktopMascot get(Supplier<AppConfig> config) {
        if (instance == null) instance = new DesktopMascot(config);
        return instance;
    }

    static void show(Supplier<AppConfig> config, Point location) {
        if (!MascotPreferences.enabled()) return;
        DesktopMascot mascot = get(config);
        if (location != null) mascot.pet.setLocation(location.x - mascot.pet.getWidth()/2,
                location.y - mascot.pet.getHeight()/2);
        mascot.shownForMinimize = false;
        mascot.showPet();
        MascotPreferences.setDetached(true);
    }

    static void open(Supplier<AppConfig> config) {
        get(config).openChat();
    }

    static void previewDrag(Supplier<AppConfig> config, Point corner, long time) {
        DesktopMascot mascot = get(config);
        if (!mascot.dragPreview) {
            mascot.stopFlight();
            mascot.dragPreview = true;
            mascot.velocity = 0;
            mascot.pet.setLocation(corner);
            mascot.showPet();
        } else {
            mascot.velocity = (corner.y - mascot.sampleY) / (double)Math.max(1, time - mascot.sampleTime);
        }
        mascot.sampleY = corner.y;
        mascot.sampleTime = time;
        mascot.pet.setLocation(corner);
    }

    static void finishDragPreview(long time) {
        if (instance == null || !instance.dragPreview) return;
        instance.dragPreview = false;
        instance.shownForMinimize = false;
        MascotPreferences.setDetached(true);
        if (time - instance.sampleTime < 150 && instance.velocity < -.45) instance.fly();
    }

    static void cancelDragPreview() {
        if (instance == null || !instance.dragPreview) return;
        instance.dragPreview = false;
        instance.hidePet();
    }

    static void hostMinimized(Supplier<AppConfig> config, boolean minimized) {
        if (minimized && MascotPreferences.docked()) {
            DesktopMascot mascot = get(config);
            mascot.dragPreview = false;
            mascot.shownForMinimize = true;
            mascot.showPet();
        } else if (!minimized && instance != null && instance.shownForMinimize) {
            instance.shownForMinimize = false;
            instance.hidePet();
        }
    }

    static void returnToInput() {
        if (instance != null) {
            instance.dragPreview = false;
            instance.shownForMinimize = false;
            instance.hidePet();
        }
        MascotPreferences.setDetached(false);
    }

    private void showPet() {
        idleSince = System.currentTimeMillis();
        pet.setVisible(true);
        animate.start();
    }

    private void hidePet() {
        grab = null;
        stopFlight();
        animate.stop();
        pet.setVisible(false);
    }
    private DesktopMascot(Supplier<AppConfig> config) {
        this.config = config;
        thinking = config.get().isThinkingEnabled();
        pet.setAlwaysOnTop(true);
        pet.setFocusableWindowState(false);
        try { pet.setBackground(new Color(0, 0, 0, 0)); }
        catch (UnsupportedOperationException ignored) { pet.setBackground(Color.WHITE); }

        JComponent body = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                long age = System.currentTimeMillis() - idleSince;
                int blink = (int)(age % 6000);
                BufferedImage image;
                if (grab != null || flight != null || dragPreview) {
                    image = DesktopPetAssets.DRAG[(int)(age / 240 % DesktopPetAssets.DRAG.length)];
                } else if (blink >= 5500) {
                    image = DesktopPetAssets.BLINK[Math.min(4, (blink - 5500) / 100)];
                } else {
                    int[] breathing = {0, 1, 2, 3, 2, 1};
                    image = DesktopPetAssets.IDLE[breathing[(int)(age / 260 % breathing.length)]];
                }
                Rectangle r = DesktopPetAssets.BODY_BOUNDS;
                Graphics2D painter = (Graphics2D)g.create();
                try {
                    painter.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    painter.drawImage(image, 0, 0, getWidth(), getHeight(), r.x, r.y, r.x+r.width, r.y+r.height, null);
                } finally {
                    painter.dispose();
                }
            }
        };
        pet.add(body);
        Rectangle crop = DesktopPetAssets.BODY_BOUNDS;
        double scale = com.formdev.flatlaf.util.UIScale.scale(100) / (double) DesktopPetAssets.REFERENCE_BOUNDS.width;
        pet.setSize((int)Math.round(crop.width*scale), (int)Math.round(crop.height*scale));
        Rectangle area = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        pet.setLocation(area.x + area.width - 135, area.y + area.height - 150);
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (e.isPopupTrigger()) { menu(body, e); return; }
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                stopFlight();
                grab = e.getPoint();
                sampleY = e.getYOnScreen();
                sampleTime = e.getWhen();
                velocity = 0;
            }

            @Override public void mouseDragged(MouseEvent e) {
                if (grab == null) return;
                int y = e.getYOnScreen();
                velocity = (y - sampleY) / (double) Math.max(1, e.getWhen() - sampleTime);
                sampleTime = e.getWhen();
                sampleY = y;
                pet.setLocation(e.getXOnScreen() - grab.x, y - grab.y);
            }

            @Override public void mouseReleased(MouseEvent e) {
                if (e.isPopupTrigger()) menu(body, e);
                if (grab == null) return;
                grab = null;
                if (MascotPreferences.overDock(e.getLocationOnScreen())) returnToInput();
                else if (e.getWhen() - sampleTime < 150 && velocity < -.45) fly();
            }

            @Override public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) openChat();
            }
        };
        body.addMouseListener(mouse);
        body.addMouseMotionListener(mouse);
        body.setToolTipText("双击打开对话");
    }

    private void stopFlight() {
        if (flight != null) { flight.stop(); flight = null; }
    }

    private void fly() {
        Rectangle area = pet.getGraphicsConfiguration().getBounds();
        int start = pet.getY();
        long began = System.nanoTime();
        double lift = Math.min(145, Math.max(25, -velocity * 78));
        flight = new Timer(16, e -> {
            double t = Math.min(1, (System.nanoTime() - began) / 1.25e9);
            pet.setLocation(pet.getX(), Math.max(area.y, start - (int)(lift*Math.sin(Math.PI*t))));
            if (t >= 1) stopFlight();
        });
        flight.start();
    }

    private void menu(JComponent body, MouseEvent event) {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem feed = new JMenuItem("喂食 · 成长值 " + growth.getInt("xp", 0));
        feed.setEnabled(System.currentTimeMillis() - growth.getLong("fed", 0) >= 3600000);
        feed.addActionListener(e -> {
            growth.putLong("fed", System.currentTimeMillis());
            award(1);
        });
        menu.add(feed);
        menu.add(createThinkingMenuItem());
        JMenuItem hide = new JMenuItem("回到输入框");
        hide.addActionListener(e -> returnToInput());
        menu.add(hide);
        menu.show(body, event.getX(), event.getY());
    }

    static JCheckBoxMenuItem thinkingMenuItem(Supplier<AppConfig> config) {
        return get(config).createThinkingMenuItem();
    }

    private JCheckBoxMenuItem createThinkingMenuItem() {
        JCheckBoxMenuItem think = new JCheckBoxMenuItem("思考模式", thinking);
        think.addActionListener(e -> thinking = think.isSelected());
        return think;
    }

    private void award(int points) { growth.putInt("xp", growth.getInt("xp", 0) + points); }

    private void openChat() {
        if (!busy && pendingReply == null && System.currentTimeMillis() - lastActive > 900000) {
            resetTemporaryConversation();
        }
        if (chat == null) {
            chat = new JDialog((Frame)null, "", false);
            chat.getAccessibleContext().setAccessibleName("灵犀对话");
            chat.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
            MainFrame.installWindowIcon(chat);
            transcript.setEditable(false);
            newConversation = new JButton("新建会话", new SidebarIcon(0));
            styleSelectionButton(newConversation);
            newConversation.setToolTipText("已发送的消息自动保存到最近");
            newConversation.addActionListener(e -> {
                if (!busy && savePendingReply()) {
                    resetTemporaryConversation();
                    input.requestFocusInWindow();
                }
            });
            JRootPane root = chat.getRootPane();
            root.putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_ICON, false);
            root.putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_TITLE, false);
            root.putClientProperty(FlatClientProperties.MENU_BAR_EMBEDDED, true);
            if (UIManager.getLookAndFeel() instanceof FlatLaf) {
                if (!FlatLaf.supportsNativeWindowDecorations()) {
                    chat.setUndecorated(true);
                    root.setWindowDecorationStyle(JRootPane.PLAIN_DIALOG);
                }
                root.putClientProperty(FlatClientProperties.USE_WINDOW_DECORATIONS, true);
            }
            JMenuBar actions = new JMenuBar();
            actions.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 0));
            actions.add(newConversation);
            chat.setJMenuBar(actions);

            int gutter = MainFrame.uiDimension(14, 14).width;
            transcript.setMargin(new Insets(gutter, gutter, gutter, gutter));
            JPanel composer = new JPanel(new BorderLayout(8, 0));
            composer.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
            sendButton = new JButton("发送");
            MainFrame.stylePrimaryButton(sendButton);
            MainFrame.styleMessageActionButton(sendButton);
            sendButton.addActionListener(e -> {
                if (busy) stopReply();
                else sendInput();
            });
            input.addActionListener(e -> sendInput());
            composer.add(input, BorderLayout.CENTER);
            composer.add(sendButton, BorderLayout.EAST);
            JScrollPane messages = new JScrollPane(transcript);
            messages.setBorder(BorderFactory.createEmptyBorder());
            chat.add(messages, BorderLayout.CENTER);
            JPanel footer = new JPanel(new BorderLayout());
            footer.add(selectionToolbar(), BorderLayout.NORTH);
            footer.add(composer, BorderLayout.SOUTH);
            chat.add(footer, BorderLayout.SOUTH);
            transcript.setBackground(new Color(248, 251, 255));
            input.setFont(UIManager.getFont("TextArea.font"));
            input.setMargin(new Insets(5, 10, 5, 10));
            input.setPreferredSize(MainFrame.uiDimension(200, 36));
            composer.setBackground(Color.WHITE);
            footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(220, 228, 238)));
            input.putClientProperty("JTextField.placeholderText", "发送消息给灵犀");


            Rectangle area = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            int width = Math.min(MainFrame.uiDimension(460, 390).width, Math.max(1, area.width - 32));
            int height = Math.min(MainFrame.uiDimension(460, 390).height, Math.max(1, area.height - 32));
            chat.setSize(width, height);
            chat.setLocationRelativeTo(null);
        }
        lastActive = System.currentTimeMillis();
        chat.setVisible(true);
        chat.toFront();
        input.requestFocusInWindow();
    }

    static void runSelection(Supplier<AppConfig> config, String action, String text) {
        if (text.isEmpty()) return;
        if (instance == null) instance = new DesktopMascot(config);
        instance.openChat();
        if ("翻译".equals(action)) instance.ask("请翻译下面选中的文本：\n" + text);
        else instance.input.setText(selectionDraft(action, text).replace('\n', ' '));
    }
    static void connectSelection(javax.swing.text.JTextComponent source, Supplier<javax.swing.text.JTextComponent> composer, Supplier<AppConfig> config) {
        JPopupMenu toolbar = new JPopupMenu();
        toolbar.setFocusable(false);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 3));
        toolbar.add(row);
        String[] selected = {""};
        String[] dismissed = {""};
        JPopupMenu options = new JPopupMenu();
        JMenuItem once = new JMenuItem("关闭本次");
        once.addActionListener(e -> { dismissed[0] = selected[0]; toolbar.setVisible(false); });
        JMenuItem always = new JMenuItem("关闭自动操作条");
        always.addActionListener(e -> { setSelectionToolbarEnabled(false); toolbar.setVisible(false); });
        options.add(once);
        options.add(always);
        row.setComponentPopupMenu(options);
        styleSelectionBar(row);
        for (String action : new String[]{"解释", "提问", "翻译", "×"}) {
            JButton button = new JButton(action);
            styleSelectionButton(button);
            button.setComponentPopupMenu(options);
            button.addActionListener(e -> {
                if ("×".equals(action)) { dismissed[0] = selected[0]; toolbar.setVisible(false); return; }
                String text = selected[0];
                dismissed[0] = text;
                toolbar.setVisible(false);
                if (text.isEmpty()) return;
                javax.swing.text.JTextComponent target = composer.get();
                if ("翻译".equals(action) || target == null) {
                    runSelection(config, action, text);
                } else {
                    String draft = target.getText();
                    if (target == source && draft.trim().equals(text)) draft = "";
                    target.setText(draft.trim().isEmpty() ? selectionDraft(action, text)
                            : draft + "\n\n" + selectionDraft(action, text));
                    target.setCaretPosition(target.getDocument().getLength());
                    target.requestFocusInWindow();
                }
            });
            row.add(button);
        }
        Timer settle = new Timer(180, event -> {
            String raw = source.getSelectedText();
            selected[0] = raw == null ? "" : raw.trim();
            if (selected[0].isEmpty()) dismissed[0] = "";
            if (!source.isShowing() || !source.isFocusOwner() || !selectionToolbarEnabled()
                    || selected[0].isEmpty() || selected[0].equals(dismissed[0])) {
                toolbar.setVisible(false);
                return;
            }
            try {
                Rectangle anchor = source.modelToView(source.getSelectionEnd());
                Rectangle viewport = source.getVisibleRect();
                if (anchor == null || !viewport.contains(anchor.getLocation())) return;
                int maxX = viewport.x + Math.max(0, viewport.width - toolbar.getPreferredSize().width);
                int x = Math.max(viewport.x, Math.min(anchor.x - toolbar.getPreferredSize().width/2, maxX));
                int y = anchor.y - toolbar.getPreferredSize().height - 6;
                toolbar.show(source, x, y < viewport.y ? anchor.y + anchor.height + 6 : y);
            } catch (BadLocationException ignored) {
                toolbar.setVisible(false);
            }
        });
        settle.setRepeats(false);
        source.addCaretListener(e -> settle.restart());
        source.addHierarchyListener(e -> { if (!source.isShowing()) toolbar.setVisible(false); });
    }

    private static String selectionDraft(String action, String text) {
        return ("解释".equals(action) ? "解释一下：" : "针对以下内容提问：") + "\n" + text
                + ("提问".equals(action) ? "\n\n我的问题：" : "");
    }

    static void styleSelectionButton(JButton button) {
        button.setFocusable(false);
        Font themeFont = UIManager.getFont("Button.font");
        if (themeFont != null) button.setFont(themeFont);
        button.setForeground(new Color(34, 54, 77));
        button.setBackground(new Color(248, 251, 255));
        int vertical = com.formdev.flatlaf.util.UIScale.scale(3);
        int horizontal = com.formdev.flatlaf.util.UIScale.scale(8);
        button.setMargin(new Insets(vertical, horizontal, vertical, horizontal));
        button.putClientProperty("JButton.buttonType", "borderless");
    }

    static void styleSelectionBar(JPanel panel) {
        panel.setBackground(new Color(248, 251, 255));
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(216, 225, 238)), BorderFactory.createEmptyBorder(2, 5, 2, 5)));
    }

    static boolean selectionToolbarEnabled() {
        return Preferences.userNodeForPackage(DesktopMascot.class).getBoolean("selectionToolbar", true);
    }

    static void setSelectionToolbarEnabled(boolean enabled) {
        Preferences.userNodeForPackage(DesktopMascot.class).putBoolean("selectionToolbar", enabled);
        if (instance != null && instance.selectionBar != null) instance.updateSelectionToolbar();
    }

    private JPanel selectionBar;
    private String selection = "";
    private String dismissedSelection = "";

    private JPanel selectionToolbar() {
        selectionBar = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 5));
        selectionBar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(207, 220, 238)));
        JPopupMenu preferences = new JPopupMenu();
        JMenuItem dismiss = new JMenuItem("关闭本次");
        dismiss.addActionListener(e -> {
            dismissedSelection = selection;
            updateSelectionToolbar();
        });
        JMenuItem disable = new JMenuItem("关闭自动操作条");
        disable.addActionListener(e -> setSelectionToolbarEnabled(false));
        preferences.add(dismiss);
        preferences.add(disable);
        selectionBar.setComponentPopupMenu(preferences);
        for (String title : new String[]{"解释", "提问", "翻译"}) {
            JButton button = new JButton(title);
            styleSelectionButton(button);
            button.setComponentPopupMenu(preferences);
            button.addActionListener(e -> {
                String text = selection;
                if (text.isEmpty() || busy) return;
                dismissedSelection = text;
                updateSelectionToolbar();
                if (!"翻译".equals(title)) {
                    input.setText(selectionDraft(title, text).replace('\n', ' '));
                    input.requestFocusInWindow();
                } else {
                    ask(("翻译".equals(title) ? "请翻译成中文" : "请解释") + "下面选中的文本：\n" + text);
                }
            });
            selectionBar.add(button);
        }
        JButton options = new JButton("×");
        styleSelectionButton(options);
        options.setToolTipText("关闭操作条选项");
        options.addActionListener(e -> { dismissedSelection = selection; updateSelectionToolbar(); });
        options.setComponentPopupMenu(preferences);
        selectionBar.add(options);
        selectionBar.setVisible(false);
        Timer settle = new Timer(160, e -> updateSelectionToolbar());
        settle.setRepeats(false);
        transcript.addCaretListener(e -> {
            String selected = transcript.getSelectedText();
            if (selected == null) { selection = ""; dismissedSelection = ""; }
            else selection = selected.trim();
            settle.restart();
        });
        return selectionBar;
    }

    private void updateSelectionToolbar() {
        selectionBar.setVisible(selectionToolbarEnabled() && !selection.isEmpty()
                && !selection.equals(dismissedSelection));
    }

    private void resetTemporaryConversation() {
        transcript.setDocument(transcript.getEditorKit().createDefaultDocument());
        bubbleId = 0;
        context.setLength(0);
        personalProject = null;
        personalConversation = null;
    }

    private void sendInput() {
        String question = input.getText().trim();
        if (!question.isEmpty() && ask(question)) input.setText("");
    }

    private boolean savePendingReply() {
        if (pendingReply == null) return true;
        try {
            saveToPersonalWork(pendingReply);
            pendingReply = null;
            return true;
        } catch (IOException ex) {
            showHistoryError(ex);
            return false;
        }
    }

    static boolean isConversationRunning(String id) {
        return instance != null && instance.busy && instance.personalConversation != null
                && id.equals(instance.personalConversation.getId());
    }

    static void conversationMoved(String id, ProjectRecord destination) {
        if (instance != null && instance.personalConversation != null
                && id.equals(instance.personalConversation.getId())) {
            instance.personalProject = destination;
        }
    }

    private void saveToPersonalWork(ConversationMessage message) throws IOException {
        if (personalProject == null) personalProject = history.recentProject();
        if (personalConversation == null) {
            personalConversation = history.createConversation(personalProject.getId(),
                    ConversationTitles.fromMessage(message.getContent()), "office");
        }
        MainFrame.saveTemporaryMessage(history, personalProject.getId(), personalConversation.getId(), message);
    }

    private void showHistoryError(IOException ex) {
        JOptionPane.showMessageDialog(chat, "无法保存对话，请检查本地存储后重试。\n" + ex.getMessage(),
                "保存对话失败", JOptionPane.ERROR_MESSAGE);
    }

    private void appendMessage(String text, boolean user) {
        StyledDocument doc = transcript.getStyledDocument();
        try {
            int start = doc.getLength();
            if (!user) {
                SimpleAttributeSet avatar = new SimpleAttributeSet();
                StyleConstants.setIcon(avatar, MascotAssets.avatar(com.formdev.flatlaf.util.UIScale.scale(22)));
                doc.insertString(doc.getLength(), " ", avatar);
                SimpleAttributeSet name = new SimpleAttributeSet();
                StyleConstants.setBold(name, true);
                StyleConstants.setFontSize(name, MainFrame.scaledRichTextSize(13));
                doc.insertString(doc.getLength(), "  灵犀\n", name);
            }
            SimpleAttributeSet body = new SimpleAttributeSet();
            StyleConstants.setFontFamily(body, "Microsoft YaHei UI");
            StyleConstants.setFontSize(body, MainFrame.scaledRichTextSize(13));
            if (user) {
                doc.insertString(start, text.trim() + "\n", body);
            } else {
                SimpleAttributeSet bold = new SimpleAttributeSet(body);
                StyleConstants.setBold(bold, true);
                SimpleAttributeSet code = new SimpleAttributeSet(body);
                StyleConstants.setFontFamily(code, Font.MONOSPACED);
                StyleConstants.setBackground(code, new Color(232, 238, 248));
                for (String line : text.trim().split("\r?\n")) {
                    MainFrame.appendMarkdownInline(doc, line, body, bold, code);
                    doc.insertString(doc.getLength(), "\n", body);
                }
            }
            SimpleAttributeSet style = new SimpleAttributeSet();
            StyleConstants.setAlignment(style, user ? StyleConstants.ALIGN_RIGHT : StyleConstants.ALIGN_LEFT);
            StyleConstants.setLeftIndent(style, user ? 48 : 8);
            StyleConstants.setRightIndent(style, user ? com.formdev.flatlaf.util.UIScale.scale(10) : 18);
            style.addAttribute("userBubble", user);
            style.addAttribute("compactUserBubble", user);
            StyleConstants.setSpaceAbove(style, user ? 3 : 0);
            StyleConstants.setSpaceBelow(style, user ? 3 : 0);
            style.addAttribute("userBubbleGroup", ++bubbleId);
            doc.setParagraphAttributes(start, doc.getLength() - start, style, true);
            doc.insertString(doc.getLength(), "\n", null);
            // Swing inherits the previous paragraph's attributes across a newline.
            doc.setParagraphAttributes(doc.getLength() - 1, 1, SimpleAttributeSet.EMPTY, true);
            doc.setParagraphAttributes(doc.getLength(), 0, SimpleAttributeSet.EMPTY, true);
        } catch (BadLocationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void stopReply() {
        SwingWorker<String, Void> worker = replyWorker;
        OpenAiCompatibleClient client = replyClient;
        if (worker != null && worker.cancel(true)) client.cancelRequest();
    }

    private boolean ask(String question) {
        if (busy || !savePendingReply()) return false;
        try {
            saveToPersonalWork(new ConversationMessage("user", question, System.currentTimeMillis()));
        } catch (IOException ex) {
            showHistoryError(ex);
            return false;
        }
        busy = true;
        lastActive = System.currentTimeMillis();
        appendMessage(question, true);
        input.setEnabled(false);
        newConversation.setEnabled(false);
        final Color sendColor = sendButton.getBackground();
        sendButton.setText("中断");
        sendButton.setBackground(MainFrame.INTERRUPT_COLOR);
        AppConfig active = config.get();
        AppConfig selected = active.withThinking(thinking, active.getThinkingParameterFormat(), active.getThinkingCustomTemplate());
        String history = context.toString();
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(selected);
        replyClient = client;
        replyWorker = new SwingWorker<String,Void>() {
            @Override protected String doInBackground() throws Exception {
                return client.chatTemporarily(question, history);
            }
            @Override protected void done() {
                try {
                    String reply = get();
                    recordReply(reply);
                    context.append("用户：").append(question).append("\n灵犀：").append(reply).append('\n');
                    if (context.length() > 9000) context.delete(0, context.length() - 9000);
                    long now = System.currentTimeMillis();
                    if (now - growth.getLong("chatReward", 0) >= 600000) {
                        growth.putLong("chatReward", now);
                        award(1);
                    }
                } catch (java.util.concurrent.CancellationException cancelled) {
                    recordReply("回答已停止。");
                } catch (Exception ex) {
                    recordReply("暂时没有收到回复，请检查模型配置后重试。");
                } finally {
                    busy = false;
                    replyWorker = null;
                    replyClient = null;
                    sendButton.setText("发送");
                    sendButton.setBackground(sendColor);
                    lastActive = System.currentTimeMillis();
                    input.setEnabled(true);
                    newConversation.setEnabled(true);
                    input.requestFocusInWindow();
                    transcript.setCaretPosition(transcript.getDocument().getLength());
                }
            }
        };
        replyWorker.execute();
        return true;
    }

    private void recordReply(String text) {
        appendMessage(text, false);
        pendingReply = new ConversationMessage("assistant", text, System.currentTimeMillis());
        savePendingReply();
    }
}
