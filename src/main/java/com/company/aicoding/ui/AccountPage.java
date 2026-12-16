package com.company.aicoding.ui;

import com.company.aicoding.account.*;
import com.formdev.flatlaf.util.UIScale;
import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.*;
import java.util.function.Consumer;

/** Welcome/login card in the same main frame as the project workspace. */
public final class AccountPage extends JPanel {
    private final long glowStart = System.nanoTime();
    private final java.util.List<float[]> trails = new ArrayList<>();
    private Point attractionCenter = new Point();
    private boolean attractionHeld;
    private double attractionStrength;
    private double attractionVelocity;

    private final javax.swing.Timer trailTimer = new javax.swing.Timer(40, e -> {
        for (java.util.Iterator<float[]> it = trails.iterator(); it.hasNext();) {
            float[] particle = it.next();

            particle[2] -= .045f;
            if (particle[2] <= 0) it.remove();
        }
        // A short press still produces a visible pulse. Damping eases the glyphs home.
        attractionVelocity = .65 * attractionVelocity + .105 * ((attractionHeld ? 1 : 0) - attractionStrength);
        attractionStrength += attractionVelocity;
        if (!attractionHeld && Math.abs(attractionStrength) + Math.abs(attractionVelocity) < .001) {
            attractionStrength = attractionVelocity = 0;
        }
        repaint();
        if (!isShowing()) ((javax.swing.Timer)e.getSource()).stop();
    });

    @Override public void removeNotify() {
        trailTimer.stop();
        trails.clear();
        attractionHeld = false;
        attractionStrength = 0;
        super.removeNotify();
    }
    private final JPasswordField password = new JPasswordField(24);
    private final JCheckBox remember = new JCheckBox("记住密码");
    private final JTextField username = new JTextField(24);
    private final JTextArea status = text("", 13);
    private final JButton login = new JButton("登录工作台"), back = new JButton("返回工作台");

    private final JFrame owner;
    private final Consumer<AccountClient.Session> onLogin;
    private int row;
    private long loginAttempt;
    private int guestKeyTaps;
    private long lastGuestKeyTap;
    private final KeyEventDispatcher guestShortcut = this::handleGuestShortcut;

    private boolean handleGuestShortcut(KeyEvent event) {
        if (!isShowing() || event.getComponent() == null
                || KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusedWindow() != owner
                || event.getKeyCode() != KeyEvent.VK_F8 || event.isControlDown()
                || event.isAltDown() || event.isMetaDown() || event.isShiftDown()) {
            guestKeyTaps = 0;
            return false;
        }
        if (event.getID() != KeyEvent.KEY_RELEASED) return false;

        long now = event.getWhen();
        guestKeyTaps = now - lastGuestKeyTap <= 1500 ? guestKeyTaps + 1 : 1;
        lastGuestKeyTap = now;
        if (guestKeyTaps < 5) return false;

        guestKeyTaps = 0;
        password.setText("");
        loginAttempt++;
        setLoginPending(false);
        onLogin.accept(AccountClient.offlineGuest());
        return true;
    }

    public AccountPage(JFrame owner, Consumer<AccountClient.Session> onLogin, Runnable onBack) {
        super(new GridBagLayout());
        this.owner = owner;
        this.onLogin = onLogin;
        setBackground(Color.WHITE);
        JPanel form = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                int radius = UIScale.scale(10);
                WorkspaceBorder.paintSoftShadow(graphics, username.getBounds(), radius, 2);
                WorkspaceBorder.paintSoftShadow(graphics, password.getBounds(), radius, 2);
                if (login.isEnabled()) WorkspaceBorder.paintSoftShadow(graphics, login.getBounds(), radius, 3);
            }
        };
        form.setOpaque(false);
        int padding = UIScale.scale(36);
        form.setBorder(BorderFactory.createEmptyBorder(0, padding, UIScale.scale(21), padding));

        JLabel brand = label("东曜·灵犀", 28, new Color(25, 44, 76));
        JPanel identity = new JPanel(new BorderLayout());
        identity.setOpaque(false);
        identity.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(26), padding, 0, padding));
        identity.add(brand, BorderLayout.NORTH);
        JLabel caption = label("员工登录", 14, new Color(62, 85, 120));
        caption.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(9), 0, 0, 0));
        JPanel loginHeading = new JPanel(new BorderLayout(0, UIScale.scale(6)));
        loginHeading.setOpaque(false);
        loginHeading.add(caption, BorderLayout.NORTH);
        JLabel localHistory = label("聊天记录保存在本机，云端无备份，换电脑不会同步。", 12, new Color(83, 104, 132));
        loginHeading.add(localHistory, BorderLayout.CENTER);
        status.setPreferredSize(new Dimension(0, UIScale.scale(22)));
        status.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(2), 0, 0, 0));
        loginHeading.add(status, BorderLayout.SOUTH);
        identity.add(loginHeading, BorderLayout.SOUTH);
        JLabel employeeLabel = label("工号", 14, new Color(67, 83, 105));
        employeeLabel.setLabelFor(username);
        addRow(form, employeeLabel);
        styleLoginField(username, "请输入员工工号");
        addRow(form, username);
        JLabel passwordLabel = label("密码", 14, new Color(67, 83, 105));
        passwordLabel.setLabelFor(password);
        addRow(form, passwordLabel);
        styleLoginField(password, "请输入密码");
        addRow(form, password);

        JPanel accountOptions = new JPanel(new BorderLayout());
        accountOptions.setOpaque(false);
        Color secondary = new Color(67, 83, 105);
        remember.setOpaque(false);
        remember.setBorder(BorderFactory.createEmptyBorder());
        remember.setForeground(secondary);
        JButton changePassword = new JButton("修改密码");
        changePassword.putClientProperty("JButton.buttonType", "borderless");
        changePassword.setForeground(secondary);
        changePassword.setMargin(new Insets(0, UIScale.scale(8), 0, 0));
        changePassword.setFont(remember.getFont());
        changePassword.addActionListener(e -> promptNewPassword(false));
        accountOptions.add(remember, BorderLayout.WEST);
        accountOptions.add(changePassword, BorderLayout.EAST);
        addRow(form, accountOptions);
        password.addActionListener(e -> authenticate());
        login.putClientProperty("FlatLaf.style",
                "hoverBackground: #2964BA; pressedBackground: #193F80; focusedBackground: #23539D;"
                + "hoverBorderColor: #2964BA; pressedBorderColor: #193F80");
        login.setRolloverEnabled(true);
        login.setBackground(new Color(35, 83, 157));
        login.setForeground(Color.WHITE);
        login.setFont(login.getFont().deriveFont(Font.BOLD, UIScale.scale(14f)));
        login.setPreferredSize(new Dimension(0, UIScale.scale(46)));
        addRow(form, login);
        back.setContentAreaFilled(false);
        back.setBorderPainted(false);
        addRow(form, back);

        JPanel card = new JPanel(new BorderLayout());
        card.setOpaque(false);
        card.add(identity, BorderLayout.NORTH);
        card.add(form, BorderLayout.CENTER);
        JPanel workspace = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Color.WHITE);
                int arc = UIScale.scale(24);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
                g.dispose();
            }
        };
        workspace.setOpaque(false);
        workspace.add(card);
        JPanel welcome = createWelcomePanel();
        JPanel composition = new JPanel(new BorderLayout(UIScale.scale(20), 0));
        composition.setOpaque(false);
        welcome.setPreferredSize(new Dimension(UIScale.scale(300), UIScale.scale(400)));
        composition.add(welcome, BorderLayout.WEST);
        composition.add(workspace, BorderLayout.CENTER);
        add(composition);
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                welcome.setVisible(getWidth() >= UIScale.scale(940));
                revalidate();
            }
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0) return;
            KeyboardFocusManager keyboard = KeyboardFocusManager.getCurrentKeyboardFocusManager();
            if (isShowing()) {
                trailTimer.start();
                keyboard.addKeyEventDispatcher(guestShortcut);
            } else {
                trailTimer.stop();
                attractionHeld = false;
                attractionStrength = attractionVelocity = 0;
                trails.clear();
                guestKeyTaps = 0;
                keyboard.removeKeyEventDispatcher(guestShortcut);
            }
        });
        java.awt.event.MouseAdapter backgroundMouse = new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                trails.clear();
                attractionCenter = e.getPoint();
                attractionHeld = true;
                attractionVelocity = .22;
            }

            @Override public void mouseDragged(java.awt.event.MouseEvent e) {
                if (attractionHeld) attractionCenter = e.getPoint();
            }

            @Override public void mouseReleased(java.awt.event.MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) attractionHeld = false;
            }

            @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                if (!trails.isEmpty()) {
                    float[] last = trails.get(trails.size() - 1);
                    if (Point.distance(last[0], last[1], e.getX(), e.getY()) < UIScale.scale(12)) return;
                }
                if (trails.size() >= 45) trails.remove(0);
                trails.add(new float[]{e.getX(), e.getY(), 1f});
                if (!trailTimer.isRunning()) trailTimer.start();
            }
        };
        addMouseListener(backgroundMouse);
        addMouseMotionListener(backgroundMouse);        login.addActionListener(e -> authenticate());
        username.addActionListener(e -> authenticate());
        back.addActionListener(e -> onBack.run());
        refresh();
    }

    private JPanel createWelcomePanel() {
        JPanel panel = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    Shape outline = new java.awt.geom.RoundRectangle2D.Float(0, 0, getWidth(), getHeight(),
                            UIScale.scale(24), UIScale.scale(24));
                    g.setPaint(new GradientPaint(0, 0, new Color(18, 43, 85),
                            getWidth(), getHeight(), new Color(40, 90, 155)));
                    g.fill(outline);
                    g.clip(outline);
                    int grid = UIScale.scale(27);
                    g.setColor(new Color(193, 222, 255, 37));
                    for (int x = grid; x < getWidth(); x += grid)
                        for (int y = grid; y < getHeight(); y += grid)
                            g.fillOval(x, y, 2, 2);
                    int ring = getWidth() * 3 / 4;
                    for (int i = 0; i < 3; i++) {
                        int step = i * UIScale.scale(22);
                        g.setColor(new Color(207, 230, 255, 33 - i * 7));
                        g.drawOval(getWidth() / 2 - ring / 2 - step, getHeight() - ring + UIScale.scale(24) - step,
                                ring + 2 * step, ring + 2 * step);
                    }
                } finally {
                    g.dispose();
                }
            }
        };
        panel.setOpaque(false);
        panel.setPreferredSize(new Dimension(UIScale.scale(300), 0));
        int inset = UIScale.scale(46);
        panel.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(53),
                UIScale.scale(40), inset, UIScale.scale(40)));
        JPanel heading = new JPanel(new BorderLayout(0, UIScale.scale(7)));
        heading.setOpaque(false);
        JLabel lockup = new JLabel(MainFrame.brandIcon("dongyao-lockup.png", 214, 78));
        lockup.setPreferredSize(new Dimension(UIScale.scale(214), UIScale.scale(78)));
        lockup.getAccessibleContext().setAccessibleName("东曜");
        heading.add(lockup, BorderLayout.NORTH);
        JLabel tagline = new JLabel(MainFrame.brandIcon("dongyao-tagline.png", 200, 22));
        tagline.getAccessibleContext().setAccessibleName("智耀万象，赋能智业");
        tagline.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), 0, 0, 0));
        heading.add(tagline, BorderLayout.SOUTH);
        panel.add(heading, BorderLayout.NORTH);
        panel.add(new LoginMascot(), BorderLayout.CENTER);

        return panel;
    }

    private static final class LoginMascot extends JComponent {
        private final Image open = frame("stand_idle_open.png");
        private final Image closed = frame("stand_idle_closed.png");
        private final javax.swing.Timer animation = new javax.swing.Timer(40, e -> repaint());
        private long started;

        LoginMascot() {
            setToolTipText("发仔");
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0) return;
                if (isShowing()) {
                    started = System.nanoTime();
                    animation.start();
                } else {
                    animation.stop();
                }
            });
        }

        private static Image frame(String name) {
            java.net.URL resource = AccountPage.class.getResource("/mascot/pet/01_Core_States/" + name);
            if (resource == null) return null;
            Image source = new ImageIcon(resource).getImage();
            java.awt.image.BufferedImage rounded = new java.awt.image.BufferedImage(
                    512, 512, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = rounded.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                java.awt.geom.Path2D outline = new java.awt.geom.Path2D.Double();
                outline.moveTo(0, 0);
                outline.lineTo(349, 0);
                outline.lineTo(349, 142);
                outline.curveTo(356, 144, 353, 121, 364, 121);
                outline.curveTo(373, 121, 380, 129, 397, 135);
                outline.lineTo(512, 135);
                outline.lineTo(512, 512);
                outline.lineTo(0, 512);
                outline.closePath();
                g.fill(outline);
                g.setComposite(AlphaComposite.SrcIn);
                g.drawImage(source, 0, 0, null);
            } finally {
                g.dispose();
            }
            return rounded;
        }

        @Override protected void paintComponent(Graphics graphics) {
            long elapsed = (System.nanoTime() - started) / 1_000_000;
            Image image = elapsed % 4800 >= 4650 && closed != null ? closed : open;
            int size = Math.min(UIScale.scale(166), Math.min(getWidth(), getHeight()));
            int floatOffset = (int)Math.round(UIScale.scale(3) * Math.sin(elapsed * Math.PI / 1600));
            if (image == null || size <= 0) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(image, (getWidth() - size) / 2, (getHeight() - size) / 2 + UIScale.scale(10) + floatOffset,
                        size, size, null);
            } finally {
                g.dispose();
            }
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getWidth() < 2 || getHeight() < 2) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setPaint(new GradientPaint(0, 0, new Color(227, 237, 253),
                    getWidth(), getHeight(), new Color(246, 249, 253)));
            g.fillRect(0, 0, getWidth(), getHeight());
            int radius = Math.max(getWidth(), getHeight());
            g.setPaint(new RadialGradientPaint(new Point(getWidth() * 4 / 5, getHeight() / 6), radius * .65f,
                    new float[]{0, 1}, new Color[]{new Color(175, 204, 248, 114), new Color(175, 204, 248, 0)}));
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double seconds = (System.nanoTime() - glowStart) / 1e9;
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, UIScale.scale(12)));
            int spacing = UIScale.scale(31);
            int responseRadius = UIScale.scale(62);
            int holdRadius = UIScale.scale(165);
            String glyphs = "0011010123456789ABCDEF{}[]<>/+=_*:;";
            for (int y = spacing; y < getHeight(); y += spacing) {
                for (int x = spacing; x < getWidth(); x += spacing) {
                    int cell = 37 * (y / spacing) + 17 * (x / spacing);
                    int rowOffset = (y / spacing % 4) * spacing / 4;
                    int glyphX = x + rowOffset + UIScale.scale(cell % 7 - 3);
                    int glyphY = y + UIScale.scale(cell % 5 - 2);
                    double response = 0;
                    double pullX = 0, pullY = 0;
                    for (float[] particle : trails) {
                        double distance = Point.distance(glyphX, glyphY, particle[0], particle[1]);
                        double influence = particle[2] * (1 - distance / responseRadius);
                        if (influence > response) {
                            response = influence;
                            pullX = (particle[0] - glyphX) * influence * .55;
                            pullY = (particle[1] - glyphY) * influence * .55;
                        }
                    }
                    if (Math.abs(attractionStrength) > .002) {
                        double dx = attractionCenter.x - glyphX, dy = attractionCenter.y - glyphY;
                        double u = Math.max(0, 1 - Math.hypot(dx, dy) / holdRadius);
                        double weight = attractionStrength * u * u * (3 - 2 * u);
                        double twist = .13 * weight;
                        pullX += dx * weight * .78 - dy * twist;
                        pullY += dy * weight * .78 + dx * twist;
                        response = Math.max(response, Math.min(1, weight * 1.6));
                    }
                    double pulse = .5 + .5 * Math.sin(seconds * .9 + cell * .37);
                    int alpha = (int)(16 + 21 * pulse + 146 * response);
                    int glyphIndex = (cell + (int)(seconds / 2 + cell * .13)) % glyphs.length();
                    if (response > .35) glyphIndex = (glyphIndex + 5) % glyphs.length();
                    g.setColor(new Color(47, 97, 169, alpha));
                    g.drawString(glyphs.substring(glyphIndex, glyphIndex + 1), glyphX + (int)Math.round(pullX),
                            glyphY + (int)Math.round(pullY));
                }
            }
            for (Component card : ((Container)getComponent(0)).getComponents()) {
                if (!card.isVisible()) continue;
                Rectangle bounds = SwingUtilities.convertRectangle(card.getParent(), card.getBounds(), this);
                for (int blur = UIScale.scale(10); blur > 0; blur--) {
                    g.setColor(new Color(23, 54, 98, 4));
                    int arc = UIScale.scale(24) + blur * 2;
                    g.fillRoundRect(bounds.x - blur, bounds.y - blur + UIScale.scale(5),
                            bounds.width + blur * 2, bounds.height + blur * 2, arc, arc);
                }
            }
        } finally {
            g.dispose();
        }
    }

    public void refresh() {
        username.setText(AccountClient.preferences().getProperty("username", "").trim());
        password.setText("");
        remember.setSelected(RememberedCredential.exists(AccountClient.configuredServer(), username.getText()));
        back.setVisible(UsageTracker.session() != null);
        showStatus("", false);
    }

    public void resume() {
        if (username.getText().isEmpty() || !remember.isSelected()) return;
        try {
            char[] saved = RememberedCredential.load(AccountClient.configuredServer(), username.getText());
            try { authenticate(saved, new char[0]); }
            finally { Arrays.fill(saved, '\0'); }
        } catch (java.io.IOException ex) {
            showStatus(ex.getMessage(), true);
        }
    }

    private void promptNewPassword(boolean first) {
        if (!login.isEnabled()) return;
        JPasswordField next = new JPasswordField(22);
        JPasswordField confirm = new JPasswordField(22);
        Object[] fields = {first ? "首次登录请设置新密码" : "请先在登录页输入当前密码",
                "新密码（8–200 位）", next, "确认新密码", confirm};
        if (JOptionPane.showConfirmDialog(owner, fields, "修改密码", JOptionPane.OK_CANCEL_OPTION)
                != JOptionPane.OK_OPTION) return;
        char[] newValue = next.getPassword();
        char[] repeated = confirm.getPassword();
        char[] current = password.getPassword();
        try {
            if (!Arrays.equals(newValue, repeated) || newValue.length < 8 || newValue.length > 200) {
                showStatus("请检查密码长度和两次输入是否一致。", true);
                return;
            }
            authenticate( current, newValue);
        } finally {
            Arrays.fill(current, '\0');
            Arrays.fill(newValue, '\0');
            Arrays.fill(repeated, '\0');
        }
    }

    private void authenticate() {
        char[] value = password.getPassword();
        try { authenticate(value, new char[0]); }
        finally { Arrays.fill(value, '\0'); }
    }

    private void authenticate(char[] value, char[] replacement) {
        if (!login.isEnabled()) return;
        final String number = username.getText().trim().toLowerCase(Locale.ROOT);
        if (!number.matches("[a-z0-9][a-z0-9_.-]{0,63}")) {
            showStatus("请输入有效工号。", true);
            return;
        }
        if (value.length == 0) { showStatus("请输入密码。", true); return; }
        final char[] attempted = value.clone(), next = replacement.clone();
        final boolean keep = remember.isSelected();
        final long attempt = ++loginAttempt;
        setLoginPending(true);
        showStatus("正在登录…", false);
        new SwingWorker<AccountClient.Session, Void>() {
            protected AccountClient.Session doInBackground() throws Exception {
                return AccountClient.loginEmployee(AccountClient.configuredServer(), number, attempted, next);
            }
            protected void done() {
                try {
                    if (attempt != loginAttempt) return;
                    AccountClient.Session session = get();
                    if (session == null) {
                        SwingUtilities.invokeLater(() -> {
                            if (attempt == loginAttempt && isShowing()) promptNewPassword(true);
                        });
                    } else {
                        AccountClient.saveEmployeePreferences(session.server, number);
                        if (keep) RememberedCredential.save(session.server, number, next.length == 0 ? attempted : next);
                        else RememberedCredential.clear();
                        password.setText("");
                        onLogin.accept(session);
                    }
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    String reason = cause.getMessage() == null ? "请检查内网连接。" : cause.getMessage();
                    if (cause instanceof java.io.InterruptedIOException &&
                            (cause instanceof java.net.SocketTimeoutException || "timeout".equalsIgnoreCase(cause.getMessage()))) {
                        reason = "连接账号后台超时，请确认已接入内网后重试。";
                    }
                    showStatus(reason, true);
                } finally {
                    Arrays.fill(attempted, '\0');
                    Arrays.fill(next, '\0');
                    if (attempt == loginAttempt) setLoginPending(false);
                }
            }
        }.execute();
    }

    private void setLoginPending(boolean pending) {
        login.setEnabled(!pending);
        password.setEnabled(!pending);
        username.setEnabled(!pending);
        back.setEnabled(!pending);
    }

    private void showStatus(String message, boolean error) {
        status.setForeground(error ? new Color(163, 52, 52) : new Color(86, 103, 128));
        status.setText(message);
        status.setToolTipText(message.isEmpty() ? null : message);
    }

    private static JLabel label(String value,int size,Color color){JLabel l=new JLabel(value);l.setAlignmentX(LEFT_ALIGNMENT);l.setFont(l.getFont().deriveFont(size>=20?Font.BOLD:Font.PLAIN,(float)UIScale.scale(size)));l.setForeground(color);return l;}
    private static JTextArea text(String value,int size){JTextArea t=new JTextArea(value);t.setColumns(32);t.setAlignmentX(LEFT_ALIGNMENT);t.setLineWrap(true);t.setWrapStyleWord(true);t.setEditable(false);t.setOpaque(false);t.setFont(UIManager.getFont("Label.font").deriveFont(UIScale.scale((float)size)));t.setForeground(new Color(100,116,139));return t;}
    private static void styleLoginField(JTextField field, String placeholder) {
        field.putClientProperty("JTextField.placeholderText", placeholder);
        field.putClientProperty("JComponent.roundRect", null);
        int padding = UIScale.scale(8);
        field.setMargin(new Insets(0, padding, 0, padding));
        field.setPreferredSize(new Dimension(UIScale.scale(440), UIScale.scale(42)));
        field.setFont(UIManager.getFont("TextField.font").deriveFont(UIScale.scale(15f)));
    }

    private void addRow(JPanel form,Component component){GridBagConstraints c=new GridBagConstraints();c.gridx=0;c.gridy=row++;c.weightx=0;c.fill=GridBagConstraints.HORIZONTAL;c.insets=new Insets(UIScale.scale(5),0,UIScale.scale(5),0);form.add(component,c);}
}









