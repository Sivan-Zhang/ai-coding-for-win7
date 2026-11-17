package com.company.aicoding.ui;

import com.company.aicoding.account.*;
import com.formdev.flatlaf.util.UIScale;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.function.Consumer;

/** Welcome/login card in the same main frame as the project workspace. */
public final class AccountPage extends JPanel {
    private final JTextField username=new JTextField(24),displayName=new JTextField(24);
    private final JPasswordField password=new JPasswordField(24),confirmation=new JPasswordField(24);
    private final JTextArea status=text("",13),subtitle=text("",13);
    private final JLabel heading=label("欢迎回来",28,new Color(31,45,66)),nameLabel=label("姓名",14,new Color(80,96,118)),passwordLabel=label("密码",14,new Color(80,96,118)),confirmationLabel=label("确认密码",14,new Color(80,96,118));
    private final JButton register=new JButton("注册账号"),reset=new JButton("重置密码"),toLogin=new JButton("返回登录");
    private final JButton login=new JButton("登录工作台"),guest=new JButton("游客临时使用"),back=new JButton("返回工作台");
    private final JPanel brand;
    private final JFrame owner;
    private final Consumer<AccountClient.Session> onLogin;
    private int row;
    private String mode="login";
    private boolean remembered,loadingPassword;private final JCheckBox remember=new JCheckBox("记住密码");private final JButton eye=new JButton();private char passwordEcho;
    public AccountPage(JFrame owner,Consumer<AccountClient.Session> onLogin,Runnable onBack){
        super(new BorderLayout(UIScale.scale(24),0));this.owner=owner;this.onLogin=onLogin;
        setBackground(new Color(246, 247, 249));setBorder(BorderFactory.createEmptyBorder(UIScale.scale(24),UIScale.scale(24),UIScale.scale(24),UIScale.scale(24)));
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
        JPanel form=new Form();form.setBackground(Color.WHITE);form.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(26),UIScale.scale(30),UIScale.scale(26),UIScale.scale(30)));
        subtitle.setRows(2);addRow(form,heading);addRow(form,subtitle);
        addRow(form,nameLabel);addRow(form,displayName);
        addRow(form,label("工号",14,new Color(80,96,118)));addRow(form,username);
        addRow(form,passwordLabel);JPanel passwordRow=new JPanel(new BorderLayout(6,0));passwordRow.setOpaque(false);passwordRow.setPreferredSize(new Dimension(UIScale.scale(420),UIScale.scale(46)));passwordRow.add(password);eye.setIcon(new Icon(){public int getIconWidth(){return UIScale.scale(18);}public int getIconHeight(){return UIScale.scale(18);}public void paintIcon(Component c,Graphics graphics,int x,int y){Graphics2D g=(Graphics2D)graphics.create();g.translate(x,y);g.scale(getIconWidth()/18d,getIconHeight()/18d);g.setColor(new Color(85,105,130));g.setStroke(new BasicStroke(1.4f));g.drawOval(1,5,16,8);g.fillOval(7,7,4,4);g.dispose();}});eye.setToolTipText("显示本次输入的密码；记住的密码不可显示");eye.setMargin(new Insets(4,6,4,6));eye.setBorderPainted(false);eye.setContentAreaFilled(false);passwordRow.add(eye,BorderLayout.EAST);addRow(form,passwordRow);addRow(form,remember);passwordEcho=password.getEchoChar();password.addFocusListener(new java.awt.event.FocusAdapter(){public void focusGained(java.awt.event.FocusEvent e){if(remembered)password.selectAll();}});eye.addActionListener(e->{if(remembered)return;password.setEchoChar(password.getEchoChar()==0?passwordEcho:(char)0);password.setHorizontalAlignment(JTextField.LEFT);password.setScrollOffset(0);password.revalidate();password.repaint();});password.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){private void change(){if(!loadingPassword){remembered=false;eye.setEnabled(true);}}public void insertUpdate(javax.swing.event.DocumentEvent e){change();}public void removeUpdate(javax.swing.event.DocumentEvent e){change();}public void changedUpdate(javax.swing.event.DocumentEvent e){}});username.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){private void change(){if(remembered){remembered=false;password.setText("");eye.setEnabled(true);}}public void insertUpdate(javax.swing.event.DocumentEvent e){change();}public void removeUpdate(javax.swing.event.DocumentEvent e){change();}public void changedUpdate(javax.swing.event.DocumentEvent e){}});remember.addActionListener(e->{if(!remember.isSelected())try{RememberedCredential.clear();}catch(Exception ex){localIssue(ex);}});addRow(form,confirmationLabel);addRow(form,confirmation);
        username.putClientProperty("JTextField.placeholderText","请输入工号");
        for(JTextField field:new JTextField[]{username,displayName,password,confirmation}){
            field.setFont(field.getFont().deriveFont((float)UIScale.scale(14)));field.setPreferredSize(new Dimension(UIScale.scale(420),UIScale.scale(42)));
            field.putClientProperty("JComponent.roundRect",true);field.setMargin(new Insets(UIScale.scale(2),UIScale.scale(10),UIScale.scale(2),UIScale.scale(10)));
        }
        JPanel actions=new JPanel(new GridLayout(1,2,UIScale.scale(10),0));actions.setOpaque(false);actions.add(guest);actions.add(login);
        login.setBackground(new Color(66, 91, 126));login.setForeground(Color.WHITE);login.setFont(login.getFont().deriveFont(Font.BOLD,(float)UIScale.scale(14)));
        guest.setFont(guest.getFont().deriveFont((float)UIScale.scale(14)));actions.setPreferredSize(new Dimension(UIScale.scale(420),UIScale.scale(44)));
        for(JButton button:new JButton[]{login,guest}){button.setMargin(new Insets(UIScale.scale(9),UIScale.scale(12),UIScale.scale(9),UIScale.scale(12)));button.putClientProperty("JButton.buttonType","roundRect");}
        addRow(form,actions);
        JPanel navigation=new JPanel(new BorderLayout());navigation.setOpaque(false);
        JPanel accountLinks=new JPanel(new FlowLayout(FlowLayout.LEFT,0,0));accountLinks.setOpaque(false);
        accountLinks.add(register);accountLinks.add(toLogin);navigation.add(accountLinks,BorderLayout.WEST);navigation.add(reset,BorderLayout.EAST);
        navigation.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3),0,UIScale.scale(10),0));
        register.setText("没有账号？立即注册");reset.setText("忘记密码？");
        for(JButton link:new JButton[]{register,reset,toLogin}){link.setBorderPainted(false);link.setContentAreaFilled(false);link.setMargin(new Insets(UIScale.scale(4),0,UIScale.scale(4),0));link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));link.setForeground(new Color(80,110,156));link.setFont(link.getFont().deriveFont((float)UIScale.scale(13)));}addRow(form,navigation);
        status.setForeground(new Color(90,107,130));status.setRows(2);addRow(form,status);addRow(form,back);
        JScrollPane scroll=new JScrollPane(form);scroll.setBorder(BorderFactory.createEmptyBorder());scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);add(scroll,BorderLayout.CENTER);
        guest.addActionListener(e->{try{AccountClient.Session s=AccountClient.guest(AccountClient.configuredServer());AccountClient.savePreferences(s.server,username.getText().trim());password.setText("");confirmation.setText("");onLogin.accept(s);}catch(Exception ex){failure("无法进入游客模式",ex);}});
        register.addActionListener(e->setMode("register"));reset.addActionListener(e->setMode("reset"));toLogin.addActionListener(e->setMode("login"));
        login.addActionListener(e->authenticate());password.addActionListener(e->authenticate());confirmation.addActionListener(e->authenticate());back.addActionListener(e->{password.setText("");confirmation.setText("");onBack.run();});refresh();
    }
    public void refresh(){Properties p=AccountClient.preferences();username.setText(p.getProperty("username",""));setMode("login");back.setVisible(UsageTracker.session()!=null);status.setText(UsageTracker.session()==null?"登录和注册需连接内网，游客可离线使用。":"当前账号："+UsageTracker.session().displayName);status.setToolTipText(UsageTracker.state());}
    private void setMode(String value){status.setForeground(new Color(90,107,130));mode=value;boolean signup="register".equals(mode),recovery="reset".equals(mode);nameLabel.setVisible(signup);displayName.setVisible(signup);confirmationLabel.setVisible(signup||recovery);confirmation.setVisible(signup||recovery);register.setVisible(!signup&&!recovery);reset.setVisible(!signup&&!recovery);toLogin.setVisible(signup||recovery);heading.setText(signup?"注册账号":recovery?"重置密码":"欢迎回来");subtitle.setText(signup?"填写姓名、唯一工号和密码，创建你的普通账号。":recovery?"提交新密码申请，由管理员核验身份后批准。":"使用工号登录，或以游客身份开始。 ");passwordLabel.setText(recovery?"新密码（至少8位）":signup?"密码（至少8位）":"密码");login.setText(signup?"注册账号":recovery?"提交重置申请":"登录工作台");password.setText("");confirmation.setText("");status.setText(recovery?"申请有效期24小时。审批通过前，原密码继续有效。":"");remember.setVisible(!recovery);restoreRemembered();revalidate();repaint();}
    private void restoreRemembered(){remembered="login".equals(mode)&&RememberedCredential.exists(AccountClient.configuredServer(),username.getText().trim());remember.setSelected(remembered);eye.setEnabled(!remembered);password.setEchoChar(passwordEcho);if(remembered){loadingPassword=true;password.setText("********");loadingPassword=false;}}
    public void doLayout(){brand.setVisible(getWidth()>UIScale.scale(1050));if(brand.isVisible())brand.setPreferredSize(new Dimension(Math.min(UIScale.scale(540),Math.round(getWidth()*.40f)),0));super.doLayout();}
    private static JLabel label(String value,int size,Color color){JLabel l=new JLabel(value);l.setAlignmentX(LEFT_ALIGNMENT);l.setFont(l.getFont().deriveFont(size>=20?Font.BOLD:Font.PLAIN,(float)UIScale.scale(size)));l.setForeground(color);return l;}
    private static JTextArea text(String value,int size){JTextArea t=new JTextArea(value);t.setColumns(32);t.setAlignmentX(LEFT_ALIGNMENT);t.setLineWrap(true);t.setWrapStyleWord(true);t.setEditable(false);t.setOpaque(false);t.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,UIScale.scale(size)));t.setForeground(new Color(100,116,139));return t;}
    private void addRow(JPanel form,Component component){GridBagConstraints c=new GridBagConstraints();c.gridx=0;c.gridy=row++;c.weightx=0;c.fill=GridBagConstraints.HORIZONTAL;c.insets=new Insets(UIScale.scale(5),0,UIScale.scale(5),0);form.add(component,c);}
    private void working(boolean busy){eye.setEnabled(!busy&&!remembered);remember.setEnabled(!busy);for(JButton button:new JButton[]{login,guest,back,register,reset,toLogin})button.setEnabled(!busy);for(JTextField field:new JTextField[]{username,password,displayName,confirmation})field.setEnabled(!busy);}
    private void authenticate(){
        if(!login.isEnabled())return;
        final String address,name=username.getText().trim();
        try{address=AccountClient.normalize(AccountClient.configuredServer());if(address.isEmpty())throw new Exception("账号服务未配置，请联系管理员或选择游客。");}catch(Exception e){failure("登录失败",e);return;}
        final String operation=mode,person=displayName.getText().trim();final boolean reuseSaved=remembered&&"login".equals(operation),saveSecret=remember.isSelected();
        final char[] secret=password.getPassword(),confirm=confirmation.getPassword();
        if(!name.matches("(?i)[a-z0-9][a-z0-9_.-]{0,63}")||secret.length==0){Arrays.fill(secret,'\0');Arrays.fill(confirm,'\0');failure("请检查输入",new Exception("请填写有效工号和密码。工号需1至64位，仅含字母、数字及_.-。"));return;}
        if(!"login".equals(operation)&&(secret.length<8||secret.length>200||!Arrays.equals(secret,confirm)||("register".equals(operation)&&person.isEmpty()))){Arrays.fill(secret,'\0');Arrays.fill(confirm,'\0');failure("请检查输入",new Exception("请填写工号、姓名（注册时）及8至200位密码，并确保两次密码一致。"));return;}
        Arrays.fill(confirm,'\0');
        working(true);status.setForeground(new Color(90,107,130));status.setText("正在提交，请稍候…");
        new SwingWorker<Object,Void>(){
            protected Object doInBackground()throws Exception{char[] actual=secret;try{if(reuseSaved)try{actual=RememberedCredential.load(address,name);}catch(Exception ex){try{RememberedCredential.clear();}catch(Exception ignored){}throw new java.io.IOException("保存的登录信息暂不可用，请重新输入密码。");}
                if("login".equals(operation)){AccountClient.Session result=AccountClient.login(address,name,actual);saveLoginChoice(address,name,actual,saveSecret);return result;}
                Map<String,Object> body=new LinkedHashMap<>();body.put("employeeNo",name);body.put("name",person);body.put("register".equals(operation)?"password":"newPassword",new String(actual));
                Object result=AccountClient.post(address,"register".equals(operation)?"/api/register":"/api/password-reset","",body);if("register".equals(operation)&&saveSecret){saveLoginChoice(address,name,actual,true);try{AccountClient.savePreferences(address,name);}catch(Exception ex){localIssue(ex);}}return result;
            }finally{Arrays.fill(secret,'\0');Arrays.fill(actual,'\0');}}
            protected void done(){try{Object result=get();if(result instanceof AccountClient.Session){try{AccountClient.savePreferences(address,name);}catch(Exception ex){localIssue(ex);}onLogin.accept((AccountClient.Session)result);}else{setMode("login");status.setText(((com.fasterxml.jackson.databind.JsonNode)result).path("message").asText("提交成功，请联系管理员。"));}}catch(Exception e){failure("login".equals(operation)?"登录失败":"register".equals(operation)?"注册失败":"重置申请失败",e);}finally{password.setText("");confirmation.setText("");working(false);if("login".equals(mode))restoreRemembered();}}
        }.execute();
    }
    private void failure(String title,Throwable error){
        Throwable cause=error;while(cause.getCause()!=null)cause=cause.getCause();String reason=cause.getMessage();
        if(cause instanceof java.net.SocketTimeoutException)reason="账号后台响应超时，请检查内网连接或稍后重试。";
        else if(cause instanceof java.net.ConnectException)reason="无法连接账号后台，请检查网络连接及服务器是否已启动。";
        else if(cause instanceof java.net.UnknownHostException)reason="无法解析账号后台地址，请检查网络配置。";
        if(reason==null||reason.trim().isEmpty())reason="请求未成功，请检查内网连接或联系管理员。";
        status.setForeground(new Color(170,55,55));status.setText(title+"，请根据提示重试。");
        JTextArea detail=text(reason,14);detail.setColumns(38);detail.setRows(4);JScrollPane scroll=new JScrollPane(detail);scroll.setBorder(BorderFactory.createEmptyBorder());
        Dimension screen=Toolkit.getDefaultToolkit().getScreenSize();scroll.setPreferredSize(new Dimension(Math.min(UIScale.scale(480),screen.width-100),Math.min(UIScale.scale(130),screen.height-120)));
        JOptionPane.showMessageDialog(this,scroll,title,JOptionPane.ERROR_MESSAGE);
    }
    private static void localIssue(Exception error){
        try{java.nio.file.Path dir=java.nio.file.Paths.get(System.getProperty("user.home"),".ai-coding-client","logs");java.nio.file.Files.createDirectories(dir);java.nio.file.Files.write(dir.resolve("account-local.log"),(new Date()+" "+error.getClass().getSimpleName()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8),java.nio.file.StandardOpenOption.CREATE,java.nio.file.StandardOpenOption.APPEND);}catch(Exception ignored){}
    }
    private static void saveLoginChoice(String server,String name,char[] secret,boolean remember){
        try{if(remember)RememberedCredential.save(server,name,secret);else RememberedCredential.clear();}catch(Exception ex){localIssue(ex);}
    }
    private static final class Form extends JPanel implements Scrollable {
        Form(){super(new GridBagLayout());}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int o,int d){return UIScale.scale(24);}
        public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(24,r.height-24);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return getParent()!=null&&getParent().getHeight()>getPreferredSize().height;}
    }
}
