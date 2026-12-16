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
    private final JTextField agentTurnsField = new JTextField(8);
    private final JCheckBox thinkingEnabledBox = new JCheckBox("默认开启模型思考");
    private final JCheckBox autoActionsBox=new JCheckBox("自动批准文件操作、命令和网页访问（可信项目）");
    private final JComboBox<String> thinkingFormatBox = new JComboBox<String>(new String[]{
            "Qwen / vLLM", "顶层 enable_thinking", "thinking.type", "reasoning_effort", "自定义 JSON"});
    private final javax.swing.JTextArea thinkingTemplateArea = new javax.swing.JTextArea(3, 34);
    private static final String[] THINKING_FORMATS = {"qwen", "flat", "deepseek", "effort", "custom"};
    private final JTextField contextTokensField = new JTextField(12);
    private final JTextField modelWindowField = new JTextField(12);
    private final JCheckBox autoModelWindowBox = new JCheckBox("优先读取接口公布的模型窗口");
    private final JComboBox<String> uiScaleBox = new JComboBox<String>(
            new String[]{"自动（推荐）", "100%", "125%", "150%", "175%", "200%"});
    private final JTextField codingConventionDocumentField = new JTextField(34);
    private final JTextField digitalDonganTemplateSvnUrlField = new JTextField(34);
    private final JTextField svnClientExecutableField = new JTextField(34);
    private final JButton advancedToggleButton = new JButton("显示高级设置");
    private final JPanel advancedPanel = new JPanel(new GridBagLayout());
    private boolean advancedSettingsVisible;
    private final JCheckBox screenshotEnabled=new JCheckBox("启用截图快捷键",ScreenshotShortcuts.enabled());
    private int screenshotKey=ScreenshotShortcuts.key(),screenshotModifiers=ScreenshotShortcuts.modifiers();
    private final JTextField screenshotShortcut=new JTextField(20);
    private final JCheckBox mascotSelectionBox = new JCheckBox("选中文字后自动显示", DesktopMascot.selectionToolbarEnabled());
    private final JCheckBox mascotEnabledBox=new JCheckBox("开启",MascotPreferences.enabled());
    private final JComboBox<String> captureModeBox=new JComboBox<>(new String[]{"自动（兼容）","系统桌面截图","当前窗口截图"});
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

        JPanel softwareForm=new JPanel(new GridBagLayout()), softwareAdvanced=new JPanel(new GridBagLayout()), developmentForm=new JPanel(new GridBagLayout());
        int softwareRow=0,softwareAdvancedRow=0,developmentRow=0;
        int row = 0;
        addRow(advancedPanel, row++, "API 地址", baseUrlField);
        addRow(advancedPanel, row++, "API Key", apiKeyField);
        addRow(advancedPanel, row++, "模型名称", modelField);
        JButton internalModel = new JButton("填入内网 Qwen 默认配置");
        internalModel.addActionListener(e -> {
            baseUrlField.setText(AppConfig.DEFAULT_MODEL_GATEWAY);
            modelField.setText("Qwen3.8-27B");
            apiKeyField.setText("");
            thinkingFormatBox.setSelectedIndex(0);
            thinkingEnabledBox.setSelected(false);
            timeoutField.setText("60");
            temperatureField.setText("0.2");
            maxTokensField.setText("8192");
            contextTokensField.setText("409600");
            modelWindowField.setText("409600");
            autoModelWindowBox.setSelected(true);
        });
        addRow(advancedPanel,row++,"快速配置",internalModel);
        JButton retrieval=new JButton("配置嵌入与重排模型");
        retrieval.addActionListener(e->{
            try{RetrievalModels.configure(this);}
            catch(java.io.IOException ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"知识库检索",JOptionPane.WARNING_MESSAGE);}
        });
        addRow(advancedPanel,row++,"知识库检索",retrieval);
        JButton updates=new JButton("检查更新 / 启动检测设置");updates.addActionListener(e->com.company.aicoding.update.UpdateController.show(getOwner()));addRow(softwareForm,softwareRow++,"软件更新",updates);
        JButton market=new JButton("打开内网软件市场");market.addActionListener(e->PluginMarketDialog.show(this));addRow(softwareForm,softwareRow++,"应用与环境",market);
        int advancedRow = row;JButton renderer=new JButton("本地 / 内网服务器预览设置");renderer.addActionListener(e->{ExtensionsDialog dialog=new ExtensionsDialog((JFrame)getOwner(),new java.util.HashSet<String>(),()->{});dialog.selectTab("预览引擎");dialog.setVisible(true);});addRow(softwareForm,softwareRow++,"文档预览",renderer);
        JButton memory=new JButton("查看 / 编辑长期记忆");memory.addActionListener(e->LocalMemory.edit(this));addRow(softwareAdvanced,softwareAdvancedRow++,"长期记忆",memory);
        JButton python=new JButton("环境检测 / 选择解释器 / 安装离线库");python.addActionListener(e->PythonEnvironmentDialog.show(this));addRow(softwareAdvanced,softwareAdvancedRow++,"Python 环境",python);
        autoActionsBox.setToolTipText("关闭时逐项确认删除、移动和命令。开启不等于系统沙箱；命令可拥有当前用户的权限。数据库权限独立。");
        autoActionsBox.addActionListener(e->{if(autoActionsBox.isSelected()&&JOptionPane.showConfirmDialog(this,
                "开启后不再逐项确认项目文件操作、网页访问和终端命令。命令可运行脚本、访问网络，并具有当前 Windows 用户权限。\n这不是操作系统沙箱，仅在可信项目使用；数据库写入仍单独确认。是否开启？",
                "自动执行授权",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE)!=JOptionPane.YES_OPTION)autoActionsBox.setSelected(false);});
        addRow(developmentForm,developmentRow++,"Agent 操作授权",autoActionsBox);
        addRow(advancedPanel, advancedRow++, "思考参数格式", thinkingFormatBox);
        thinkingTemplateArea.setLineWrap(true);
        thinkingTemplateArea.setToolTipText("自定义参数用 ${enabled} 表示开关；例如 {\"chat_template_kwargs\":{\"enable_thinking\":${enabled}}}");
        thinkingTemplateArea.setWrapStyleWord(true);
        javax.swing.JScrollPane thinkingScroll=new javax.swing.JScrollPane(thinkingTemplateArea,javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        int templateHeight=Math.max(90,thinkingTemplateArea.getFontMetrics(thinkingTemplateArea.getFont()).getHeight()*3+20);
        thinkingScroll.setPreferredSize(new java.awt.Dimension(0,templateHeight));thinkingScroll.setMinimumSize(new java.awt.Dimension(0,templateHeight));
        addRow(advancedPanel, advancedRow++, "自定义思考参数", thinkingScroll);
        thinkingFormatBox.addActionListener(e -> thinkingTemplateArea.setEnabled(thinkingFormatBox.getSelectedIndex() == 4));
        addRow(developmentForm, developmentRow++, "代码命名规范要求", buildCodingConventionDocumentField());
        addRow(developmentForm, developmentRow++, "数字东安模板 SVN 地址", digitalDonganTemplateSvnUrlField);
        addRow(developmentForm, developmentRow++, "SVN 客户端路径（可选）", buildSvnClientExecutableField());

        addRow(advancedPanel, advancedRow++, "超时时间（秒）", timeoutField);
        addRow(advancedPanel, advancedRow++, "温度", temperatureField);
        addRow(advancedPanel, advancedRow++, "最大输出 Token", maxTokensField);
        addRow(advancedPanel, advancedRow++, "最大工具轮次", agentTurnsField);
        agentTurnsField.setToolTipText("工具规划与执行的轮数；长文档分段生成不受此轮次限制，可随时中断。");
        addRow(advancedPanel, advancedRow++, "模型思考", thinkingEnabledBox);
        addRow(advancedPanel, advancedRow++, "总上下文预算（Token）", contextTokensField);
        addRow(advancedPanel, advancedRow++, "模型窗口（手动备用，Token）", modelWindowField);
        addRow(advancedPanel, advancedRow++, "自动对齐模型窗口", autoModelWindowBox);
        contextTokensField.setToolTipText("包含输入与输出预留；实际预算取此值与服务模型窗口的较小值，接近预算自动压缩历史和参考摘录。");
        modelWindowField.setToolTipText("接口未公布窗口时使用此值；请填写内网服务器实际部署窗口，不是模型宣传上限。");
        addRow(softwareForm, softwareRow++, "界面缩放（重启生效）", uiScaleBox);
        addRow(softwareForm,softwareRow++,"发仔",mascotEnabledBox);
        addRow(softwareForm,softwareRow++,"发仔文本操作条",mascotSelectionBox);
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
        JPanel software=new JPanel(new BorderLayout(0,8));software.add(softwareForm,BorderLayout.NORTH);
        JPanel extra=new JPanel(new BorderLayout());JButton expand=new JButton("显示高级设置");softwareAdvanced.setVisible(false);expand.addActionListener(e->{boolean visible=!softwareAdvanced.isVisible();softwareAdvanced.setVisible(visible);softwareAdvanced.revalidate();software.revalidate();software.repaint();expand.setText(visible?"收起高级设置":"显示高级设置");});extra.add(expand,BorderLayout.NORTH);extra.add(softwareAdvanced,BorderLayout.CENTER);software.add(extra,BorderLayout.CENTER);
        javax.swing.JTabbedPane tabs=new javax.swing.JTabbedPane();tabs.addTab("软件设置",settingsScroll(software));tabs.addTab("模型设置",settingsScroll(forms));tabs.addTab("快捷键",settingsScroll(buildShortcutForm()));tabs.addTab("开发与权限",settingsScroll(developmentForm));content.add(tabs,BorderLayout.CENTER);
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
        setResizable(true);
        java.awt.Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(900,screen.width-80), Math.min(640,screen.height-100));
        setLocationRelativeTo(getOwner());
    }

    private static final class SettingsViewport extends JPanel implements javax.swing.Scrollable {
        SettingsViewport(JPanel form){super(new BorderLayout());add(form,BorderLayout.NORTH);}
        public java.awt.Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(java.awt.Rectangle r,int orientation,int direction){return com.formdev.flatlaf.util.UIScale.scale(20);}
        public int getScrollableBlockIncrement(java.awt.Rectangle r,int orientation,int direction){return Math.max(20,r.height-40);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }
    private javax.swing.JScrollPane settingsScroll(JPanel form){
        javax.swing.JScrollPane scroll=new javax.swing.JScrollPane(new SettingsViewport(form),javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder(12,8,8,8));scroll.getVerticalScrollBar().setUnitIncrement(com.formdev.flatlaf.util.UIScale.scale(20));return scroll;
    }
    private JPanel buildShortcutForm(){
        JPanel form=new JPanel(new GridBagLayout());screenshotShortcut.setEditable(false);screenshotShortcut.putClientProperty("recordingScreenshotShortcut",Boolean.TRUE);screenshotShortcut.setText(ScreenshotShortcuts.label(screenshotKey,screenshotModifiers));
        screenshotShortcut.setToolTipText("点击后按下新的组合键");screenshotShortcut.addKeyListener(new java.awt.event.KeyAdapter(){public void keyPressed(java.awt.event.KeyEvent e){e.consume();int k=e.getKeyCode(),m=e.getModifiersEx()&0x3C0;if(k==16||k==17||k==18||k==157||k==524)return;if((m&(128|512|256))==0)return;screenshotKey=k;screenshotModifiers=m;screenshotShortcut.setText(ScreenshotShortcuts.label(k,m));}});
        addRow(form,0,"截图",screenshotEnabled);addRow(form,1,"快捷键",screenshotShortcut);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,0,0));JButton reset=new JButton("恢复 Alt+A");reset.addActionListener(e->{screenshotKey=ScreenshotShortcuts.DEFAULT_KEY;screenshotModifiers=ScreenshotShortcuts.DEFAULT_MODIFIERS;screenshotShortcut.setText(ScreenshotShortcuts.label(screenshotKey,screenshotModifiers));});actions.add(reset);JButton capture=new JButton("立即截图");capture.addActionListener(e->MainFrame.captureScreenshot());actions.add(capture);addRow(form,2,"",actions);
        captureModeBox.setSelectedIndex(java.util.Arrays.asList("auto","native","window").indexOf(ScreenshotShortcuts.captureMode()));addRow(form,3,"截图方式",captureModeBox);
        JLabel status=new JLabel(ScreenshotHotkey.status());addRow(form,4,"状态",status);javax.swing.Timer timer=new javax.swing.Timer(700,e->status.setText(ScreenshotHotkey.status()));timer.start();addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosed(java.awt.event.WindowEvent e){timer.stop();}});return form;
    }

    private void toggleAdvancedSettings() {
        advancedSettingsVisible = !advancedSettingsVisible;
        advancedPanel.setVisible(advancedSettingsVisible);
        advancedToggleButton.setText(advancedSettingsVisible ? "收起高级设置" : "显示高级设置");
        advancedPanel.revalidate();
        getContentPane().revalidate();
        repaint();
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
        java.awt.Dimension minimum=field.getMinimumSize();field.setMinimumSize(new java.awt.Dimension(0,minimum.height));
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

    private JPanel buildSvnClientExecutableField() {
        JPanel panel = new JPanel(new BorderLayout(6, 0));
        panel.add(svnClientExecutableField, BorderLayout.CENTER);
        JButton chooseButton = new JButton("选择...");
        chooseButton.setToolTipText("可选择 svn.exe 或 TortoiseSVN 的 TortoiseProc.exe；留空时自动探测");
        chooseButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                chooseSvnClientExecutable();
            }
        });
        panel.add(chooseButton, BorderLayout.EAST);
        return panel;
    }

    private void chooseSvnClientExecutable() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择 SVN 客户端程序");
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setFileFilter(new FileNameExtensionFilter("程序文件 (*.exe)", "exe"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            svnClientExecutableField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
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
        agentTurnsField.setText(String.valueOf(config.getAgentMaxTurns()));
        thinkingEnabledBox.setSelected(config.isThinkingEnabled());
        autoActionsBox.setSelected(config.isAutoApproveAgentActions());
        for (int i = 0; i < THINKING_FORMATS.length; i++)
            if (THINKING_FORMATS[i].equals(config.getThinkingParameterFormat())) thinkingFormatBox.setSelectedIndex(i);
        thinkingTemplateArea.setText(config.getThinkingCustomTemplate());
        thinkingTemplateArea.setEnabled(thinkingFormatBox.getSelectedIndex() == 4);
        contextTokensField.setText(String.valueOf(config.getContextWindowTokens()));
        modelWindowField.setText(String.valueOf(config.getModelWindowTokens()));
        autoModelWindowBox.setSelected(config.isAutoDetectModelWindow());
        uiScaleBox.setSelectedItem(uiScaleLabel(config.getUiScalePercent()));
        codingConventionDocumentField.setText(config.getCodingConventionDocumentPath());
        digitalDonganTemplateSvnUrlField.setText(config.getDigitalDonganTemplateSvnUrl());
        svnClientExecutableField.setText(config.getSvnClientExecutablePath());
    }

    private void approve() {
        try {
            config = buildConfigFromFields();
            ScreenshotShortcuts.save(screenshotEnabled.isSelected(),screenshotKey,screenshotModifiers);
            ScreenshotShortcuts.saveCaptureMode(new String[]{"auto","native","window"}[Math.max(0,captureModeBox.getSelectedIndex())]);
            MascotPreferences.save(mascotEnabledBox.isSelected());
            DesktopMascot.setSelectionToolbarEnabled(mascotSelectionBox.isSelected());
            approved = true;
            dispose();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "设置无效", JOptionPane.ERROR_MESSAGE);
        }
    }

    private AppConfig buildConfigFromFields() {
        String format = THINKING_FORMATS[thinkingFormatBox.getSelectedIndex()];
        String template = thinkingTemplateArea.getText().trim();
        try {
            com.company.aicoding.ai.ThinkingOptions.parameters(format, template, true);
            com.company.aicoding.ai.ThinkingOptions.parameters(format, template, false);
        } catch (java.io.IOException ex) { throw new IllegalArgumentException(ex.getMessage()); }
        return new AppConfig(
                requireText(baseUrlField, "API 地址"),
                new String(apiKeyField.getPassword()),
                requireText(modelField, "模型名称"),
                parsePositiveInt(timeoutField.getText(), "超时时间"),
                parseTemperature(temperatureField.getText()),
                parsePositiveInt(maxTokensField.getText(), "最大输出 Token"),
                !thinkingEnabledBox.isSelected(),
                config.getMaxFileBytes(),
                config.getMaxTotalBytes(),
                config.isDatabaseEnabled(),
                config.getDatabaseDriverClass(),
                config.getDatabaseDriverJar(),
                config.getDatabaseJdbcUrl(),
                config.getDatabaseUsername(),
                config.getDatabasePassword(),
                config.getDatabaseSchema(),
                config.getDatabaseMaxRows(),
                config.getDatabaseQueryTimeoutSeconds(),
                parsePositiveInt(agentTurnsField.getText(), "最大工具轮次"),
                config.getMaxContextChars(),
                readCodingConventionDocumentPath(),
                readUiScalePercent(),
                config.getDatabaseType(),
                requireText(digitalDonganTemplateSvnUrlField, "数字东安模板 SVN 地址"),
                readSvnClientExecutablePath()
        ).withThinking(thinkingEnabledBox.isSelected(), format, template)
                .withContextBudget(parsePositiveInt(contextTokensField.getText(), "总上下文 Token"),
                        parsePositiveInt(modelWindowField.getText(), "模型窗口 Token"), autoModelWindowBox.isSelected()).withDatabaseRole(config.getDatabaseRole()).withDatabaseRemark(config.getDatabaseRemark()).withAutoApproveAgentActions(autoActionsBox.isSelected());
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

    private String readSvnClientExecutablePath() {
        String value = svnClientExecutableField.getText() == null ? "" : svnClientExecutableField.getText().trim();
        if (value.length() == 0) {
            return "";
        }
        File executable = new File(value);
        if (!executable.isFile() || !executable.getName().toLowerCase().endsWith(".exe")) {
            throw new IllegalArgumentException("SVN 客户端路径必须指向存在的 .exe 文件。\n可选择 svn.exe 或 TortoiseProc.exe。");
        }
        try {
            return executable.getCanonicalPath();
        } catch (java.io.IOException e) {
            throw new IllegalArgumentException("无法读取 SVN 客户端程序路径。");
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
                OpenAiCompatibleClient client = new OpenAiCompatibleClient(testConfig);
                String reply = client.testConnection();
                return (reply.length() > 160 ? reply.substring(0,160) + "..." : reply)
                        + "\n\n" + client.getLastContextStatus();
            }

            @Override
            protected void done() {
                testButton.setEnabled(true);
                testButton.setText("测试连接");
                try {
                    String response = get();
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
