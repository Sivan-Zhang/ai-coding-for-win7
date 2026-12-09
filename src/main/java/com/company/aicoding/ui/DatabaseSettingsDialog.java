package com.company.aicoding.ui;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.config.DatabaseConnectionHistory;
import com.company.aicoding.database.DatabaseConnectionProfile;
import com.company.aicoding.database.DatabaseQueryService;
import com.company.aicoding.database.DemoDatabaseInitializer;
import com.company.aicoding.log.AuditLogger;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import com.formdev.flatlaf.util.UIScale;

/** Database settings with enterprise-friendly Oracle and DM connection forms. */
public class DatabaseSettingsDialog extends JDialog {
    private final AuditLogger auditLogger = AuditLogger.getDefault();
    private final JCheckBox enabledBox = new JCheckBox("允许数据修改（勾选：可查询、新增、修改、删除；不勾选：仅可查询）");
    private final JComboBox<DatabaseConnectionProfile.Type> databaseTypeBox =
            new JComboBox<DatabaseConnectionProfile.Type>(DatabaseConnectionProfile.Type.values());
    private final JTextField remarkField = new JTextField(26);
    private final JTextField hostField = new JTextField(26);
    private final JTextField portField = new JTextField(8);
    private final JLabel targetLabel = new JLabel("服务名");
    private final JTextField targetField = new JTextField(20);
    private final JComboBox<String> oracleTargetModeBox = new JComboBox<String>(new String[]{"服务名", "SID"});
    private final JTextField usernameField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);
    private final JComboBox<String> roleBox = new JComboBox<String>(new String[]{"Normal（default）", "SYSDBA", "SYSOPER"});
    private final JTextField schemaField = new JTextField(20);
    private final JTextField jdbcUrlField = new JTextField(34);
    // Persisted internally for DatabaseQueryService. Known database types never expose the class name for editing.
    private final JTextField driverClassField = new JTextField(34);
    private final JTextField driverJarField = new JTextField(34);
    private final JTextField connectionOptionsField = new JTextField(34);
    private final JTextField maxRowsField = new JTextField(8);
    private final JTextField timeoutField = new JTextField(8);
    private final JLabel driverStatusLabel = new JLabel();
    private final JPanel advancedPanel = new JPanel(new GridBagLayout());
    private final JButton advancedButton = new JButton("更多连接选项");

    private boolean approved;
    private boolean loading;
    private AppConfig config;

    public DatabaseSettingsDialog(JFrame owner, AppConfig config) {
        super(owner, "数据库连接设置", true);
        this.config = config;
        initUi();
        loadValues(config);
    }

    private void initUi() {
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBackground(new Color(241, 245, 249));
        content.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JPanel titlePanel = new JPanel(new BorderLayout(0, 3));
        titlePanel.setBackground(new Color(30, 41, 59));
        titlePanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(51, 65, 85)),
                BorderFactory.createEmptyBorder(10, 13, 10, 13)));
        JLabel title = new JLabel("数据库连接设置");
        title.setForeground(Color.WHITE);
        title.setFont(title.getFont().deriveFont(Font.BOLD, (float) UIScale.scale(17)));
        JLabel subtitle = new JLabel("选择数据库类型后自动填充连接格式和内置驱动。查询始终可用，写入需额外授权。 ");
        subtitle.setForeground(new Color(203, 213, 225));
        subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, (float) UIScale.scale(12)));
        titlePanel.add(title, BorderLayout.NORTH);
        titlePanel.add(subtitle, BorderLayout.SOUTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(203, 213, 225)),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        JComboBox<Object> history = new JComboBox<>();
        String placeholder = "选择已保存的连接";
        history.addItem(placeholder);
        history.setPrototypeDisplayValue(placeholder);
        try {
            for (DatabaseConnectionHistory.Entry entry : DatabaseConnectionHistory.load()) history.addItem(entry);
        } catch (Exception ex) {
            history.setToolTipText("无法读取连接历史");
        }
        JButton deleteHistory = new JButton("删除历史");
        deleteHistory.setEnabled(false);
        history.addActionListener(event -> {
            Object item = history.getSelectedItem();
            deleteHistory.setEnabled(item instanceof DatabaseConnectionHistory.Entry);
            if (!(item instanceof DatabaseConnectionHistory.Entry)) return;
            try {
                loadValues(((DatabaseConnectionHistory.Entry) item).configuration());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "无法读取此连接的保存密码。可以删除该记录，或重新输入连接信息。",
                        "历史连接", JOptionPane.WARNING_MESSAGE);
            }
        });
        int row = 0;
        deleteHistory.addActionListener(event -> {
            Object item = history.getSelectedItem();
            if (!(item instanceof DatabaseConnectionHistory.Entry)) return;
            if (JOptionPane.showConfirmDialog(this, "删除这条历史连接及其历史中保存的密码？",
                    "删除历史连接", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
            try {
                java.util.List<DatabaseConnectionHistory.Entry> remaining =
                        DatabaseConnectionHistory.remove((DatabaseConnectionHistory.Entry) item);
                history.setSelectedIndex(0);
                while (history.getItemCount() > 1) history.removeItemAt(1);
                for (DatabaseConnectionHistory.Entry entry : remaining) history.addItem(entry);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "无法删除历史连接", JOptionPane.ERROR_MESSAGE);
            }
        });
        JPanel historyPanel = new JPanel(new BorderLayout(6, 0));
        historyPanel.setOpaque(false);
        historyPanel.add(history, BorderLayout.CENTER);
        historyPanel.add(deleteHistory, BorderLayout.EAST);
        addRow(form, row++, "历史连接", historyPanel);
        remarkField.putClientProperty("JTextField.placeholderText", "选填，例如生产库（只读）");
        addRow(form, row++, "连接备注", remarkField);
        addRow(form, row++, "数据库类型", databaseTypeBox);
        addRow(form, row++, "主机 / IP", hostField);
        addRow(form, row++, "端口", portField);
        JPanel targetPanel = new JPanel(new BorderLayout(6, 0));
        targetPanel.setOpaque(false);
        targetPanel.add(targetField, BorderLayout.CENTER);
        targetPanel.add(oracleTargetModeBox, BorderLayout.EAST);
        addRow(form, row++, targetLabel, targetPanel);
        addRow(form, row++, "用户名", usernameField);
        addRow(form, row++, "密码", passwordField);
        addRow(form, row++, "连接角色", roleBox);
        roleBox.setToolTipText("Oracle 管理角色；Normal 为默认。SYSDBA 权限很高，业务查询建议使用普通只读账号。角色不取消软件的写入确认。");
        addRow(form, row++, "JDBC 连接预览", jdbcUrlField);

        advancedPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(191, 219, 254)),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        advancedPanel.setBackground(new Color(248, 250, 252));
        int advancedRow = 0;
        addRow(advancedPanel, advancedRow++, "数据库功能", enabledBox);
        JPanel driverPanel = new JPanel(new BorderLayout(6, 0));
        JPanel driverActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        driverActions.setOpaque(false);
        JButton uploadDriverButton = new JButton("上传更新驱动");
        uploadDriverButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                importDriver();
            }
        });
        JButton restoreDriverButton = new JButton("恢复默认驱动");
        restoreDriverButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                restoreDefaultDriver();
            }
        });
        driverActions.add(uploadDriverButton);
        driverActions.add(restoreDriverButton);
        driverPanel.add(driverStatusLabel, BorderLayout.CENTER);
        driverPanel.add(driverActions, BorderLayout.EAST);
        addRow(advancedPanel, advancedRow++, "数据库驱动", driverPanel);
        addRow(advancedPanel, advancedRow++, "默认 Schema（可选）", schemaField);
        addRow(advancedPanel, advancedRow++, "连接参数（可选）", connectionOptionsField);
        addRow(advancedPanel, advancedRow++, "最大返回行数", maxRowsField);
        addRow(advancedPanel, advancedRow++, "查询超时（秒）", timeoutField);
        JLabel driverHint = new JLabel("Oracle 11g 建议 ojdbc6.jar/ojdbc7.jar；12c 建议 ojdbc8.jar；DM8 使用 DmJdbcDriver8.jar 或旧版 DmJdbcDriver18.jar。");
        driverHint.setForeground(new Color(100, 116, 139));
        GridBagConstraints hintConstraints = new GridBagConstraints();
        hintConstraints.gridx = 1;
        hintConstraints.gridy = advancedRow;
        hintConstraints.anchor = GridBagConstraints.WEST;
        hintConstraints.insets = new Insets(2, 4, 2, 4);
        advancedPanel.add(driverHint, hintConstraints);
        advancedPanel.setVisible(false);

        advancedButton.setFocusPainted(false);
        advancedButton.setForeground(new Color(30, 64, 175));
        advancedButton.setBackground(new Color(239, 246, 255));
        advancedButton.putClientProperty("JButton.buttonType", "roundRect");
        advancedButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                boolean visible = !advancedPanel.isVisible();
                advancedPanel.setVisible(visible);
                advancedButton.setText(visible ? "收起连接选项" : "更多连接选项");
                pack();
                setLocationRelativeTo(getOwner());
            }
        });
        JPanel morePanel = new JPanel(new BorderLayout(0, 4));
        morePanel.setOpaque(false);
        morePanel.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        morePanel.add(advancedButton, BorderLayout.NORTH);
        morePanel.add(advancedPanel, BorderLayout.CENTER);

        JTextArea hint = new JTextArea(
                "常规配置无需手写 JDBC URL 或驱动类：选择数据库类型后会自动生成，并使用 EXE 内置的对应 JDBC 驱动。\n"
                        + "查询可直接执行；数据和表结构变更会先展示 SQL；删除对象、删除数据或清空表还需要手动输入确认文字。",
                3, 58);
        hint.setLineWrap(true);
        hint.setWrapStyleWord(true);
        hint.setEditable(false);
        hint.setOpaque(false);
        hint.setBorder(BorderFactory.createEmptyBorder(8, 2, 2, 2));
        hint.setForeground(new Color(71, 85, 105));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.setOpaque(false);
        JButton demoButton = new JButton("初始化本地演示库");
        styleActionButton(demoButton, false);
        demoButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                initializeDemoDatabase();
            }
        });
        JButton demoQueryButton = new JButton("验证演示查询");
        styleActionButton(demoQueryButton, false);
        demoQueryButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                testDemoQuery(demoQueryButton);
            }
        });
        JButton testButton = new JButton("测试连接");
        styleActionButton(testButton, false);
        testButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                testDatabase(testButton);
            }
        });
        JButton cancelButton = new JButton("取消");
        styleActionButton(cancelButton, false);
        cancelButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        JButton saveButton = new JButton("保存");
        styleActionButton(saveButton, true);
        saveButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                approve();
            }
        });
        buttons.add(demoButton);
        buttons.add(demoQueryButton);
        buttons.add(testButton);
        buttons.add(cancelButton);
        buttons.add(saveButton);

        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.setOpaque(false);
        center.add(form, BorderLayout.NORTH);
        center.add(morePanel, BorderLayout.CENTER);
        JPanel body = new JPanel(new BorderLayout(0, 6));
        body.setOpaque(false);
        body.add(center, BorderLayout.NORTH);
        body.add(hint, BorderLayout.CENTER);
        content.add(titlePanel, BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        add(content);
        bindProfileListeners();
        pack();
        setResizable(true);
        setLocationRelativeTo(getOwner());
    }

    private void styleActionButton(JButton button, boolean primary) {
        button.setFocusPainted(false);
        button.setMargin(new Insets(6, 12, 6, 12));
        button.putClientProperty("JButton.buttonType", "roundRect");
        if (primary) {
            button.setBackground(new Color(37, 99, 235));
            button.setForeground(Color.WHITE);
            button.setFont(button.getFont().deriveFont(Font.BOLD));
        }
    }

    private void bindProfileListeners() {
        databaseTypeBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!loading) {
                    updateFieldsForType(true);
                }
            }
        });
        oracleTargetModeBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateFieldsForType(false);
            }
        });
        DocumentListener listener = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updatePreview(); }
            @Override public void removeUpdate(DocumentEvent e) { updatePreview(); }
            @Override public void changedUpdate(DocumentEvent e) { updatePreview(); }
        };
        hostField.getDocument().addDocumentListener(listener);
        portField.getDocument().addDocumentListener(listener);
        targetField.getDocument().addDocumentListener(listener);
        connectionOptionsField.getDocument().addDocumentListener(listener);
        jdbcUrlField.getDocument().addDocumentListener(new DocumentListener(){
            private void updateRole(){roleBox.setEnabled(jdbcUrlField.getText().trim().startsWith("jdbc:oracle:"));}
            public void insertUpdate(DocumentEvent e){updateRole();}public void removeUpdate(DocumentEvent e){updateRole();}public void changedUpdate(DocumentEvent e){updateRole();}
        });
    }

    private void addRow(JPanel form, int row, String label, java.awt.Component field) {
        addRow(form, row, new JLabel(label), field);
    }

    private void addRow(JPanel form, int row, JLabel label, java.awt.Component field) {
        GridBagConstraints labelConstraints = new GridBagConstraints();
        labelConstraints.gridx = 0;
        labelConstraints.gridy = row;
        labelConstraints.anchor = GridBagConstraints.WEST;
        labelConstraints.insets = new Insets(4, 4, 4, 8);
        form.add(label, labelConstraints);
        GridBagConstraints fieldConstraints = new GridBagConstraints();
        fieldConstraints.gridx = 1;
        fieldConstraints.gridy = row;
        fieldConstraints.weightx = 1.0d;
        fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
        fieldConstraints.insets = new Insets(4, 4, 4, 4);
        form.add(field, fieldConstraints);
    }

    private void loadValues(AppConfig value) {
        remarkField.setText(value.getDatabaseRemark());
        loading = true;
        DatabaseConnectionProfile profile = DatabaseConnectionProfile.fromStored(
                value.getDatabaseType(), value.getDatabaseDriverClass(), value.getDatabaseDriverJar(),
                value.getDatabaseJdbcUrl());
        // New and previously unconfigured connections start enabled; an explicitly configured
        // connection can still remain disabled as a deliberate safety choice.
        enabledBox.setSelected(value.isDatabaseEnabled() || value.getDatabaseJdbcUrl().trim().length() == 0);
        databaseTypeBox.setSelectedItem(profile.getType());
        hostField.setText(profile.getHost());
        portField.setText(profile.getPort());
        targetField.setText(profile.getTarget());
        oracleTargetModeBox.setSelectedIndex(profile.isOracleSid() ? 1 : 0);
        usernameField.setText(value.getDatabaseUsername());
        roleBox.setSelectedIndex("SYSDBA".equals(value.getDatabaseRole())?1:"SYSOPER".equals(value.getDatabaseRole())?2:0);
        passwordField.setText(value.getDatabasePassword());
        schemaField.setText(profile.getType() != DatabaseConnectionProfile.Type.H2_DEMO
                && "PUBLIC".equalsIgnoreCase(value.getDatabaseSchema()) ? "" : value.getDatabaseSchema());
        jdbcUrlField.setText(value.getDatabaseJdbcUrl());
        driverClassField.setText(value.getDatabaseDriverClass());
        driverJarField.setText(value.getDatabaseDriverJar());
        connectionOptionsField.setText(profile.getOptions());
        maxRowsField.setText(String.valueOf(value.getDatabaseMaxRows()));
        timeoutField.setText(String.valueOf(value.getDatabaseQueryTimeoutSeconds()));
        loading = false;
        updateFieldsForType(false);
    }

    private void updateFieldsForType(boolean applyDefaults) {
        DatabaseConnectionProfile.Type type = selectedType();
        boolean oracle = isOracle(type);
        roleBox.setEnabled(oracle || (type == DatabaseConnectionProfile.Type.CUSTOM && jdbcUrlField.getText().trim().startsWith("jdbc:oracle:")));
        boolean ordinary = oracle || type == DatabaseConnectionProfile.Type.DAMENG_8;
        boolean custom = type == DatabaseConnectionProfile.Type.CUSTOM;
        hostField.setEnabled(ordinary);
        portField.setEnabled(ordinary);
        targetField.setEnabled(oracle);
        oracleTargetModeBox.setVisible(oracle);
        targetLabel.setText(oracle ? (oracleTargetModeBox.getSelectedIndex() == 1 ? "SID" : "服务名")
                : (type == DatabaseConnectionProfile.Type.DAMENG_8 ? "实例说明" : "连接说明"));
        jdbcUrlField.setEditable(custom);
        jdbcUrlField.setBackground(custom ? Color.WHITE : new Color(241, 245, 249));
        connectionOptionsField.setEnabled(ordinary);
        if (type == DatabaseConnectionProfile.Type.DAMENG_8) {
            targetField.setText("达梦连接只需主机和端口");
        } else if (type == DatabaseConnectionProfile.Type.H2_DEMO) {
            targetField.setText("本地演示数据库");
        } else if (custom) {
            targetField.setText("请直接填写 JDBC URL");
        } else if (targetField.getText().startsWith("达梦") || targetField.getText().startsWith("本地")
                || targetField.getText().startsWith("请直接")) {
            targetField.setText("");
        }
        if (ordinary && (driverJarField.getText().trim().length() == 0
                || !new File(driverJarField.getText().trim()).isFile())) {
            driverJarField.setText(findBundledDriver(type));
        }
        if (ordinary && driverClassField.getText().trim().length() == 0) {
            driverClassField.setText(DatabaseConnectionProfile.defaultDriverClass(type));
        }
        if (applyDefaults && ordinary) {
            driverClassField.setText(DatabaseConnectionProfile.defaultDriverClass(type));
            portField.setText(oracle ? "1521" : "5236");
            if ("PUBLIC".equalsIgnoreCase(schemaField.getText().trim())) {
                schemaField.setText("");
            }
        }
        if (applyDefaults && type == DatabaseConnectionProfile.Type.H2_DEMO) {
            driverClassField.setText(DemoDatabaseInitializer.DEFAULT_DRIVER_CLASS);
            driverJarField.setText("");
            jdbcUrlField.setText(DemoDatabaseInitializer.DEFAULT_JDBC_URL);
        }
        updatePreview();
        updateDriverStatus();
    }

    private void updatePreview() {
        if (loading || selectedType() == DatabaseConnectionProfile.Type.CUSTOM
                || selectedType() == DatabaseConnectionProfile.Type.H2_DEMO) {
            return;
        }
        DatabaseConnectionProfile profile = DatabaseConnectionProfile.of(selectedType(), hostField.getText(),
                portField.getText(), targetField.getText(), oracleTargetModeBox.getSelectedIndex() == 1,
                connectionOptionsField.getText());
        jdbcUrlField.setText(profile.buildJdbcUrl(""));
    }

    private void updateDriverStatus() {
        DatabaseConnectionProfile.Type type = selectedType();
        if (type == DatabaseConnectionProfile.Type.H2_DEMO) {
            driverStatusLabel.setText("H2 演示驱动已内置");
            return;
        }
        if (type == DatabaseConnectionProfile.Type.CUSTOM) {
            driverStatusLabel.setText("自定义 JDBC 请在现有设置中保留驱动路径");
            return;
        }
        File jar = new File(driverJarField.getText());
        if (jar.isFile()) {
            driverStatusLabel.setText("正在使用：" + jar.getName());
        } else {
            driverStatusLabel.setText("内置驱动未找到，请重新安装软件包");
        }
    }

    private void importDriver() {
        DatabaseConnectionProfile.Type type = selectedType();
        if (type == DatabaseConnectionProfile.Type.H2_DEMO || type == DatabaseConnectionProfile.Type.CUSTOM) {
            JOptionPane.showMessageDialog(this, "本数据库类型不需要上传驱动。", "数据库驱动", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("上传数据库 JDBC 驱动 JAR");
        chooser.setFileFilter(new FileNameExtensionFilter("Java 驱动包 (*.jar)", "jar"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            File source = chooser.getSelectedFile().getCanonicalFile();
            File folder = driverFolder(type);
            if (!folder.isDirectory() && !folder.mkdirs()) {
                throw new IllegalStateException("无法创建驱动目录：" + folder.getAbsolutePath());
            }
            File target = new File(folder, source.getName());
            Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            driverJarField.setText(target.getAbsolutePath());
            driverClassField.setText(DatabaseConnectionProfile.defaultDriverClass(type));
            updateDriverStatus();
            JOptionPane.showMessageDialog(this, "已上传并切换到新驱动：" + target.getName(),
                    "数据库驱动", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "上传驱动失败", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void restoreDefaultDriver() {
        DatabaseConnectionProfile.Type type = selectedType();
        if (type == DatabaseConnectionProfile.Type.H2_DEMO || type == DatabaseConnectionProfile.Type.CUSTOM) {
            JOptionPane.showMessageDialog(this, "本数据库类型没有可恢复的内置驱动。", "数据库驱动", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        driverJarField.setText(findBundledDriver(type));
        driverClassField.setText(DatabaseConnectionProfile.defaultDriverClass(type));
        updateDriverStatus();
    }

    private File driverFolder(DatabaseConnectionProfile.Type type) {
        String name = type == DatabaseConnectionProfile.Type.ORACLE_11G ? "oracle-11g"
                : type == DatabaseConnectionProfile.Type.ORACLE_12C ? "oracle-12c" : "dameng-dm8";
        return new File(new File(AppConfig.DEFAULT_FILE.getParentFile(), "drivers"), name);
    }

    private String findBundledDriver(DatabaseConnectionProfile.Type type) {
        String path = type == DatabaseConnectionProfile.Type.ORACLE_11G
                ? "drivers\\oracle-11g\\ojdbc6-11.2.0.4.jar"
                : type == DatabaseConnectionProfile.Type.ORACLE_12C
                ? "drivers\\oracle-12c\\ojdbc8-12.2.0.1.jar"
                : "drivers\\dameng-dm8\\DmJdbcDriver8-8.1.5.45.jar";
        File driver = new File(System.getProperty("user.dir"), path);
        return driver.isFile() ? driver.getAbsolutePath() : "";
    }

    private boolean isOracle(DatabaseConnectionProfile.Type type) {
        return type == DatabaseConnectionProfile.Type.ORACLE_11G || type == DatabaseConnectionProfile.Type.ORACLE_12C;
    }

    private DatabaseConnectionProfile.Type selectedType() {
        Object selected = databaseTypeBox.getSelectedItem();
        return selected instanceof DatabaseConnectionProfile.Type
                ? (DatabaseConnectionProfile.Type) selected : DatabaseConnectionProfile.Type.CUSTOM;
    }

    private void approve() {
        try {
            config = buildConfig();
            approved = true;
            dispose();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "数据库设置无效", JOptionPane.ERROR_MESSAGE);
        }
    }

    private AppConfig buildConfig() {
        DatabaseConnectionProfile.Type type = selectedType();
        String url = DatabaseConnectionProfile.of(type, hostField.getText(), portField.getText(), targetField.getText(),
                oracleTargetModeBox.getSelectedIndex() == 1, connectionOptionsField.getText()).buildJdbcUrl(jdbcUrlField.getText());
        String driverClass = type == DatabaseConnectionProfile.Type.CUSTOM ? driverClassField.getText().trim()
                : DatabaseConnectionProfile.defaultDriverClass(type);
        validateConnection(type, url, driverClass);
        return new AppConfig(config.getApiBaseUrl(), config.getApiKey(), config.getModel(), config.getTimeoutSeconds(),
                config.getTemperature(), config.getMaxTokens(), config.isDisableQwenThinking(),
                config.getMaxFileBytes(), config.getMaxTotalBytes(), enabledBox.isSelected(), driverClass,
                driverJarField.getText().trim(), url, usernameField.getText().trim(),
                new String(passwordField.getPassword()), schemaField.getText().trim(),
                parsePositiveInt(maxRowsField.getText(), "最大返回行数"),
                parsePositiveInt(timeoutField.getText(), "查询超时"), config.getAgentMaxTurns(),
                config.getMaxContextChars(), config.getCodingConventionDocumentPath(), config.getUiScalePercent(),
                type.name(), config.getDigitalDonganTemplateSvnUrl(), config.getSvnClientExecutablePath())
                .withThinking(config.isThinkingEnabled(), config.getThinkingParameterFormat(), config.getThinkingCustomTemplate())
                .withContextBudget(config.getContextWindowTokens(), config.getModelWindowTokens(), config.isAutoDetectModelWindow())
                .withDatabaseRole(url.startsWith("jdbc:oracle:")?(roleBox.getSelectedIndex()==1?"SYSDBA":roleBox.getSelectedIndex()==2?"SYSOPER":"NORMAL"):"NORMAL").withDatabaseRemark(remarkField.getText()).withAutoApproveAgentActions(config.isAutoApproveAgentActions());
    }

    private void validateConnection(DatabaseConnectionProfile.Type type, String url, String driverClass) {
        if (isOracle(type) || type == DatabaseConnectionProfile.Type.DAMENG_8) {
            if (hostField.getText().trim().length() == 0) {
                throw new IllegalArgumentException("请填写数据库主机或 IP 地址。");
            }
            int port = parsePositiveInt(portField.getText(), "端口");
            if (port > 65535) {
                throw new IllegalArgumentException("端口必须在 1 到 65535 之间。");
            }
            if (isOracle(type) && targetField.getText().trim().length() == 0) {
                throw new IllegalArgumentException("Oracle 请填写服务名或 SID。");
            }
        }
        if (url.length() == 0 || !url.startsWith("jdbc:")) {
            throw new IllegalArgumentException("请填写有效的 JDBC 连接地址。");
        }
        if (driverClass.length() == 0) {
            throw new IllegalArgumentException("当前数据库类型没有可用的 JDBC 驱动。");
        }
        if (type != DatabaseConnectionProfile.Type.H2_DEMO && type != DatabaseConnectionProfile.Type.CUSTOM
                && !new File(driverJarField.getText()).isFile()) {
            throw new IllegalArgumentException("请先在“更多连接选项”中导入企业已获授权的官方 JDBC 驱动 JAR。");
        }
    }

    private void testDatabase(final JButton button) {
        final AppConfig testConfig;
        try {
            testConfig = buildConfig();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "数据库设置无效", JOptionPane.ERROR_MESSAGE);
            return;
        }
        button.setEnabled(false);
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws Exception {
                auditLogger.log("database_test_start", "enabled=" + testConfig.isDatabaseEnabled()
                        + " url=" + testConfig.getDatabaseJdbcUrl());
                return new DatabaseQueryService(testConfig).testConnection();
            }

            @Override protected void done() {
                button.setEnabled(true);
                try {
                    JOptionPane.showMessageDialog(DatabaseSettingsDialog.this,
                            "数据库连接成功：\n" + get(), "数据库连接测试", JOptionPane.INFORMATION_MESSAGE);
                    auditLogger.log("database_test_success", "url=" + testConfig.getDatabaseJdbcUrl());
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    auditLogger.log("database_test_failed", "url=" + testConfig.getDatabaseJdbcUrl()
                            + " type=" + cause.getClass().getName());
                    JOptionPane.showMessageDialog(DatabaseSettingsDialog.this,
                            cause.getMessage(), "数据库连接测试失败", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void initializeDemoDatabase() {
        try {
            DemoDatabaseInitializer.ensureDatabase();
            loading = true;
            enabledBox.setSelected(true);
            databaseTypeBox.setSelectedItem(DatabaseConnectionProfile.Type.H2_DEMO);
            usernameField.setText("sa");
            passwordField.setText("");
            schemaField.setText("PUBLIC");
            jdbcUrlField.setText(DemoDatabaseInitializer.DEFAULT_JDBC_URL);
            driverClassField.setText(DemoDatabaseInitializer.DEFAULT_DRIVER_CLASS);
            driverJarField.setText("");
            loading = false;
            updateFieldsForType(false);
            JOptionPane.showMessageDialog(this, "本地演示数据库已初始化。\n示例表：employee_leave\n点击保存后即可在数据库页面提问。",
                    "演示数据库", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "初始化演示数据库失败", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void testDemoQuery(final JButton button) {
        if (selectedType() != DatabaseConnectionProfile.Type.H2_DEMO) {
            JOptionPane.showMessageDialog(this, "请先选择“本地演示库 H2”，然后初始化演示库。",
                    "验证演示查询", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        final AppConfig testConfig;
        try {
            testConfig = buildConfig();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "演示数据库设置无效", JOptionPane.ERROR_MESSAGE);
            return;
        }
        button.setEnabled(false);
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws Exception {
                DemoDatabaseInitializer.ensureDatabase(testConfig.getDatabaseJdbcUrl());
                return new DatabaseQueryService(testConfig).executeReadOnly(
                        "SELECT employee_name, department, annual_leave_total - annual_leave_used AS remaining_annual_leave "
                                + "FROM employee_leave ORDER BY id").toDisplayText();
            }

            @Override protected void done() {
                button.setEnabled(true);
                try {
                    JOptionPane.showMessageDialog(DatabaseSettingsDialog.this,
                            "本地演示查询成功：\n\n" + get(), "验证演示查询", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    JOptionPane.showMessageDialog(DatabaseSettingsDialog.this,
                            cause.getMessage(), "演示查询失败", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private int parsePositiveInt(String value, String label) {
        try {
            int result = Integer.parseInt(value.trim());
            if (result <= 0) throw new NumberFormatException();
            return result;
        } catch (Exception ex) {
            throw new IllegalArgumentException(label + "必须是正整数。");
        }
    }

    public boolean isApproved() { return approved; }
    public AppConfig getConfig() { return config; }
}
