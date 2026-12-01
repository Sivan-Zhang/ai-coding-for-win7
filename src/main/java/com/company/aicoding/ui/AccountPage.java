package com.company.aicoding.ui;

import com.company.aicoding.account.*;
import com.formdev.flatlaf.util.UIScale;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.function.Consumer;

/** Welcome/login card in the same main frame as the project workspace. */
public final class AccountPage extends JPanel {
    private final JTextField username = new JTextField(24);
    private final JTextArea status = text("", 13);
    private final JButton login = new JButton("登录工作台"), back = new JButton("返回工作台");
    private final JPanel brand;
    private final JFrame owner;
    private final Consumer<AccountClient.Session> onLogin;
    private int row;

    public AccountPage(JFrame owner, Consumer<AccountClient.Session> onLogin, Runnable onBack) {
        super(new BorderLayout(UIScale.scale(24), 0));
        this.owner = owner;
        this.onLogin = onLogin;
        setBackground(new Color(246,247,249));
        setBorder(BorderFactory.createEmptyBorder(24,24,24,24));
        brand=new JPanel(new BorderLayout()){
            protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setPaint(new GradientPaint(0,0,new Color(38, 48, 65),getWidth(),getHeight(),new Color(66, 86, 116)));g.fillRoundRect(0,0,getWidth(),getHeight(),32,32);g.setColor(new Color(255,255,255,12));g.fillOval(getWidth()/2,getHeight()/2,getWidth(),getWidth());g.dispose();}
        };
        brand.setOpaque(false);brand.setPreferredSize(new Dimension(UIScale.scale(440),0));brand.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(48),UIScale.scale(36),UIScale.scale(36),UIScale.scale(36)));
        JPanel intro=new JPanel();intro.setOpaque(false);intro.setLayout(new BoxLayout(intro,BoxLayout.Y_AXIS));
        intro.add(label("DONGAN CODEWISE",12,new Color(198, 214, 237)));intro.add(Box.createVerticalStrut(UIScale.scale(28)));
        intro.add(label("东安智码",32,Color.WHITE));intro.add(Box.createVerticalStrut(UIScale.scale(18)));
        JTextArea slogan=text("让思路落地\n让开发更从容",21);slogan.setRows(2);slogan.setMaximumSize(new Dimension(Integer.MAX_VALUE,UIScale.scale(76)));slogan.setForeground(Color.WHITE);intro.add(slogan);
        intro.add(Box.createVerticalStrut(UIScale.scale(30)));
        JTextArea description=text("连接你的模型、代码与数据。\n在熟悉的本地工作台，完成编码、分析与协作。",13);description.setRows(3);description.setMaximumSize(new Dimension(Integer.MAX_VALUE,UIScale.scale(85)));description.setForeground(new Color(216, 227, 242));intro.add(description);
        brand.add(intro,BorderLayout.NORTH);
        JTextArea footer=text("智码开发  /  办公助手  /  数据库\n本地文件 · 灵活接入 · 数智赋能",12);footer.setRows(2);footer.setPreferredSize(new Dimension(UIScale.scale(250),UIScale.scale(46)));footer.setForeground(new Color(201, 216, 237));brand.add(footer,BorderLayout.SOUTH);add(brand,BorderLayout.WEST);
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        username.putClientProperty("JTextField.placeholderText", "请输入工号");
        username.setPreferredSize(new Dimension(UIScale.scale(340), UIScale.scale(42)));
        addRow(form, label("欢迎回来", 28, new Color(31,45,66)));
        addRow(form, label("工号", 14, new Color(80,96,118)));
        addRow(form, username);
        addRow(form, login);
        status.setRows(2);
        addRow(form, status);
        addRow(form, back);
        add(form, BorderLayout.CENTER);
        login.addActionListener(e -> authenticate(true));
        username.addActionListener(e -> authenticate(true));
        back.addActionListener(e -> onBack.run());
        refresh();
    }

    public void refresh() {
        username.setText(AccountClient.preferences().getProperty("username", ""));
        back.setVisible(UsageTracker.session() != null);
        status.setText("");
    }

    public void resume() {
        if (AccountClient.preferences().getProperty("employeeLogin", "").equals(username.getText())
                && !username.getText().isEmpty()) authenticate(false);
    }

    private void authenticate(boolean interactive) {
        if (!login.isEnabled()) return;
        final String number = username.getText().trim().toLowerCase(Locale.ROOT);
        if (!number.matches("[a-z0-9][a-z0-9_.-]{0,63}")) {
            status.setText("请输入有效工号。");
            return;
        }
        login.setEnabled(false);
        username.setEnabled(false);
        back.setEnabled(false);
        status.setText("正在登录…");
        new SwingWorker<AccountClient.Session, Void>() {
            protected AccountClient.Session doInBackground() throws Exception {
                AccountClient.Session session = AccountClient.loginEmployee(AccountClient.configuredServer(), number);
                AccountClient.saveEmployeePreferences(session.server, number);
                return session;
            }
            protected void done() {
                try {
                    onLogin.accept(get());
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    String reason = cause.getMessage() == null ? "请检查内网连接。" : cause.getMessage();
                    status.setText(reason);
                    if (interactive) JOptionPane.showMessageDialog(owner, reason, "登录失败", JOptionPane.WARNING_MESSAGE);
                } finally {
                    login.setEnabled(true);
                    username.setEnabled(true);
                    back.setEnabled(true);
                }
            }
        }.execute();
    }

    private static JLabel label(String value,int size,Color color){JLabel l=new JLabel(value);l.setAlignmentX(LEFT_ALIGNMENT);l.setFont(l.getFont().deriveFont(size>=20?Font.BOLD:Font.PLAIN,(float)UIScale.scale(size)));l.setForeground(color);return l;}
    private static JTextArea text(String value,int size){JTextArea t=new JTextArea(value);t.setColumns(32);t.setAlignmentX(LEFT_ALIGNMENT);t.setLineWrap(true);t.setWrapStyleWord(true);t.setEditable(false);t.setOpaque(false);t.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,UIScale.scale(size)));t.setForeground(new Color(100,116,139));return t;}
    private void addRow(JPanel form,Component component){GridBagConstraints c=new GridBagConstraints();c.gridx=0;c.gridy=row++;c.weightx=0;c.fill=GridBagConstraints.HORIZONTAL;c.insets=new Insets(UIScale.scale(5),0,UIScale.scale(5),0);form.add(component,c);}
}
