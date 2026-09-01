package com.company.aicoding.ui;

import com.company.aicoding.ai.OpenAiCompatibleClient;
import com.company.aicoding.config.AppConfig;
import com.company.aicoding.log.AuditLogger;
import com.company.aicoding.project.ProjectFileTypes;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;

public class SettingsDialog extends JDialog {
    private final AuditLogger auditLogger = AuditLogger.getDefault();

    private final JTextField baseUrlField = new JTextField(34);
    private final JPasswordField apiKeyField = new JPasswordField(34);
    private final JTextField modelField = new JTextField(20);
    private final JTextField timeoutField = new JTextField(8);
    private final JTextField temperatureField = new JTextField(8);
    private final JTextField maxTokensField = new JTextField(8);
    private final JCheckBox disableQwenThinkingBox = new JCheckBox("关闭 Qwen 思考输出");
    private final JTextField maxFileBytesField = new JTextField(12);
    private final JTextField maxTotalBytesField = new JTextField(12);
    private final JComboBox<String> uiScaleBox = new JComboBox<String>(
            new String[]{"自动（推荐）", "100%", "125%", "150%", "175%"});
    private final JTextField codingConventionDocumentField = new JTextField(34);
    private final JButton advancedToggleButton = new JButton("显示高级设置");
    private final JPanel advancedPanel = new JPanel(new GridBagLayout());
    private boolean advancedSettingsVisible;
    private boolean approved;
    private AppConfig config;

    public SettingsDialog(JFrame owner, AppConfig config) {
        super(owner, "设置", true);
        this.config = config;
        initUi();
        loadValues(config);
    }

    private void initUi() {
        JPanel content = new JPanel(new BorderLayout(0, 6));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        JPanel commonForm = new JPanel(new GridBagLayout());

        int row = 0;
        addRow(commonForm, row++, "API 地址", baseUrlField);
        addRow(commonForm, row++, "API Key", apiKeyField);
        addRow(commonForm, row++, "模型名称", modelField);
        addRow(commonForm, row++, "代码命名规范要求", buildCodingConventionDocumentField());

        int advancedRow = 0;
        addRow(advancedPanel, advancedRow++, "超时时间（秒）", timeoutField);
        addRow(advancedPanel, advancedRow++, "温度", temperatureField);
        addRow(advancedPanel, advancedRow++, "最大输出 Token", maxTokensField);
        addRow(advancedPanel, advancedRow++, "Qwen 思考", disableQwenThinkingBox);
        addRow(advancedPanel, advancedRow++, "单文件大小限制", maxFileBytesField);
        addRow(advancedPanel, advancedRow++, "总上下文大小限制", maxTotalBytesField);
        addRow(advancedPanel, advancedRow++, "界面缩放（重启生效）", uiScaleBox);
        advancedPanel.setVisible(false);

        JPanel advancedHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        advancedHeader.add(advancedToggleButton);
        advancedToggleButton.setToolTipText("展开后可调整超时、温度和上下文等高级参数");
        advancedToggleButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggleAdvancedSettings();
            }
        });
        JPanel forms = new JPanel(new BorderLayout(0, 6));
        forms.add(commonForm, BorderLayout.NORTH);
        JPanel advancedSection = new JPanel(new BorderLayout(0, 6));
        advancedSection.add(advancedHeader, BorderLayout.NORTH);
        advancedSection.add(advancedPanel, BorderLayout.CENTER);
        forms.add(advancedSection, BorderLayout.CENTER);
        content.add(forms, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton testButton = new JButton("测试连接");
        testButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                testConnection(testButton);
            }
        });
        JButton cancelButton = new JButton("取消");
        cancelButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        JButton saveButton = new JButton("保存");
        saveButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                approve();
            }
        });
        buttons.add(testButton);
        buttons.add(cancelButton);
        buttons.add(saveButton);

        add(content, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        pack();
        setResizable(false);
        setLocationRelativeTo(getOwner());
    }

    private void toggleAdvancedSettings() {
        advancedSettingsVisible = !advancedSettingsVisible;
        advancedPanel.setVisible(advancedSettingsVisible);
        advancedToggleButton.setText(advancedSettingsVisible ? "收起高级设置" : "显示高级设置");
        pack();
        setLocationRelativeTo(getOwner());
    }

    private void addRow(JPanel form, int row, String label, JTextField field) {
        addRow(form, row, label, (java.awt.Component) field);
    }

    private void addRow(JPanel form, int row, String label, java.awt.Component field) {
        GridBagConstraints labelConstraints = new GridBagConstraints();
        labelConstraints.gridx = 0;
        labelConstraints.gridy = row;
        labelConstraints.anchor = GridBagConstraints.WEST;
        labelConstraints.insets = new Insets(4, 4, 4, 8);
        form.add(new JLabel(label), labelConstraints);

        GridBagConstraints fieldConstraints = new GridBagConstraints();
        fieldConstraints.gridx = 1;
        fieldConstraints.gridy = row;
        fieldConstraints.weightx = 1.0d;
        fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
        fieldConstraints.insets = new Insets(4, 4, 4, 4);
        form.add(field, fieldConstraints);
    }

    private JPanel buildCodingConventionDocumentField() {
        JPanel panel = new JPanel(new BorderLayout(6, 0));
        panel.add(codingConventionDocumentField, BorderLayout.CENTER);
        JButton chooseButton = new JButton("选择...");
        chooseButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                chooseCodingConventionDocument();
            }
        });
        panel.add(chooseButton, BorderLayout.EAST);
        return panel;
    }

    private void chooseCodingConventionDocument() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择代码命名规范 Word 文档");
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setFileFilter(new FileNameExtensionFilter("Word 文档 (*.doc, *.docx)", "doc", "docx"));
        String currentPath = codingConventionDocumentField.getText().trim();
        if (currentPath.length() > 0) {
            File currentFile = new File(currentPath);
            chooser.setSelectedFile(currentFile);
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            codingConventionDocumentField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void loadValues(AppConfig config) {
        baseUrlField.setText(config.getApiBaseUrl());
        apiKeyField.setText(config.getApiKey());
        modelField.setText(config.getModel());
        timeoutField.setText(String.valueOf(config.getTimeoutSeconds()));
        temperatureField.setText(String.valueOf(config.getTemperature()));
        maxTokensField.setText(String.valueOf(config.getMaxTokens()));
        disableQwenThinkingBox.setSelected(config.isDisableQwenThinking());
        maxFileBytesField.setText(String.valueOf(config.getMaxFileBytes()));
        maxTotalBytesField.setText(String.valueOf(config.getMaxTotalBytes()));
        uiScaleBox.setSelectedItem(uiScaleLabel(config.getUiScalePercent()));
        codingConventionDocumentField.setText(config.getCodingConventionDocumentPath());
    }

    private void approve() {
        try {
            config = buildConfigFromFields();
            approved = true;
            dispose();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "设置无效", JOptionPane.ERROR_MESSAGE);
        }
    }

    private AppConfig buildConfigFromFields() {
        return new AppConfig(
                requireText(baseUrlField, "API 地址"),
                new String(apiKeyField.getPassword()),
                requireText(modelField, "模型名称"),
                parsePositiveInt(timeoutField.getText(), "超时时间"),
                parseTemperature(temperatureField.getText()),
                parsePositiveInt(maxTokensField.getText(), "最大输出 Token"),
                disableQwenThinkingBox.isSelected(),
                parsePositiveLong(maxFileBytesField.getText(), "单文件大小限制"),
                parsePositiveLong(maxTotalBytesField.getText(), "总上下文大小限制"),
                config.isDatabaseEnabled(),
                config.getDatabaseDriverClass(),
                config.getDatabaseDriverJar(),
                config.getDatabaseJdbcUrl(),
                config.getDatabaseUsername(),
                config.getDatabasePassword(),
                config.getDatabaseSchema(),
                config.getDatabaseMaxRows(),
                config.getDatabaseQueryTimeoutSeconds(),
                config.getAgentMaxTurns(),
                config.getMaxContextChars(),
                readCodingConventionDocumentPath(),
                readUiScalePercent(),
                config.getDatabaseType()
        );
    }

    private String uiScaleLabel(int value) {
        return value <= 0 ? "自动（推荐）" : value + "%";
    }

    private int readUiScalePercent() {
        String value = String.valueOf(uiScaleBox.getSelectedItem());
        if (value.startsWith("自动")) {
            return 0;
        }
        return Integer.parseInt(value.replace("%", ""));
    }

    private String readCodingConventionDocumentPath() {
        String value = codingConventionDocumentField.getText() == null ? "" : codingConventionDocumentField.getText().trim();
        if (value.length() == 0) {
            return "";
        }
        File document = new File(value);
        if (!document.isFile()) {
            throw new IllegalArgumentException("代码命名规范 Word 文档不存在或无法读取。");
        }
        if (!ProjectFileTypes.isWordDocument(document)) {
            throw new IllegalArgumentException("代码命名规范文档仅支持 .doc 或 .docx。");
        }
        try {
            return document.getCanonicalPath();
        } catch (java.io.IOException e) {
            throw new IllegalArgumentException("无法读取代码命名规范 Word 文档。");
        }
    }

    private void testConnection(final JButton testButton) {
        final AppConfig testConfig;
        try {
            testConfig = buildConfigFromFields();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "设置无效", JOptionPane.ERROR_MESSAGE);
            return;
        }

        testButton.setEnabled(false);
        testButton.setText("测试中...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                auditLogger.log("api_test_start", "baseUrl=" + testConfig.getApiBaseUrl()
                        + " model=" + testConfig.getModel());
                return new OpenAiCompatibleClient(testConfig).testConnection();
            }

            @Override
            protected void done() {
                testButton.setEnabled(true);
                testButton.setText("测试连接");
                try {
                    String response = get();
                    if (response.length() > 160) {
                        response = response.substring(0, 160) + "...";
                    }
                    JOptionPane.showMessageDialog(SettingsDialog.this,
                            "连接成功。\n模型响应：" + response,
                            "连接测试", JOptionPane.INFORMATION_MESSAGE);
                    auditLogger.log("api_test_success", "baseUrl=" + testConfig.getApiBaseUrl()
                            + " model=" + testConfig.getModel());
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    auditLogger.log("api_test_failed", "baseUrl=" + testConfig.getApiBaseUrl()
                            + " model=" + testConfig.getModel() + " type=" + cause.getClass().getName());
                    JOptionPane.showMessageDialog(SettingsDialog.this,
                            cause.getMessage(), "连接测试失败", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private String requireText(JTextField field, String label) {
        String value = field.getText() == null ? "" : field.getText().trim();
        if (value.length() == 0) {
            throw new IllegalArgumentException(label + "不能为空。");
        }
        return value;
    }

    private int parsePositiveInt(String value, String label) {
        try {
            int result = Integer.parseInt(value.trim());
            if (result <= 0) {
                throw new NumberFormatException();
            }
            return result;
        } catch (Exception e) {
            throw new IllegalArgumentException(label + "必须是正整数。");
        }
    }

    private long parsePositiveLong(String value, String label) {
        try {
            long result = Long.parseLong(value.trim());
            if (result <= 0L) {
                throw new NumberFormatException();
            }
            return result;
        } catch (Exception e) {
            throw new IllegalArgumentException(label + "必须是正整数。");
        }
    }

    private double parseTemperature(String value) {
        try {
            double result = Double.parseDouble(value.trim());
            if (result < 0.0d || result > 2.0d) {
                throw new NumberFormatException();
            }
            return result;
        } catch (Exception e) {
            throw new IllegalArgumentException("温度必须在 0 到 2 之间。");
        }
    }

    public boolean isApproved() {
        return approved;
    }

    public AppConfig getConfig() {
        return config;
    }
}
