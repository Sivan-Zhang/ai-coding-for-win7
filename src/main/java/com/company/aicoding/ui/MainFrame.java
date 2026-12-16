package com.company.aicoding.ui;

import com.company.aicoding.ai.OpenAiCompatibleClient;
import com.company.aicoding.agent.AgentAction;
import com.company.aicoding.agent.AgentIntentResolver;
import com.company.aicoding.agent.CommandSafetyValidator;
import com.company.aicoding.agent.VisibleTerminalBridge;
import com.company.aicoding.agent.ProjectAgentTools;
import com.company.aicoding.agent.AgentToolRegistry;
import com.company.aicoding.agent.AgentRuntime;
import com.company.aicoding.apply.BackupService;
import com.company.aicoding.apply.ChangeValidator;
import com.company.aicoding.config.AppConfig;
import com.company.aicoding.context.ContextBudgeter;
import com.company.aicoding.context.RequestContextManager;
import java.util.HashMap;
import java.util.Map;


import com.company.aicoding.database.DatabaseQueryResult;
import com.company.aicoding.database.DatabaseQueryService;
import com.company.aicoding.database.DatabaseCatalog;
import com.company.aicoding.database.DatabaseAgentRuntime;
import com.company.aicoding.database.DatabaseSchema;
import com.company.aicoding.database.DatabaseSqlPlan;
import com.company.aicoding.database.DatabaseOperation;
import com.company.aicoding.database.DatabaseSessionState;
import com.company.aicoding.database.SqlSafetyValidator;
import com.company.aicoding.diff.LineDiff;
import com.company.aicoding.diff.LineDiffRow;
import com.company.aicoding.log.AuditLogger;
import com.company.aicoding.log.ErrorLogger;
import com.company.aicoding.model.AiChangeResponse;
import com.company.aicoding.model.AiFileChange;
import com.company.aicoding.model.SelectedFile;
import com.company.aicoding.project.EditableFile;
import com.company.aicoding.project.FileContextReader;
import com.company.aicoding.project.FileNode;
import com.company.aicoding.project.ProjectFileService;
import com.company.aicoding.project.ProjectFileTypes;
import com.company.aicoding.project.ProjectPaths;
import com.company.aicoding.project.ProjectScanner;
import com.company.aicoding.project.SvnTemplateProjectService;
import com.company.aicoding.session.AgentTraceStep;
import com.company.aicoding.session.ConversationMessage;
import com.company.aicoding.session.ConversationRecord;
import com.company.aicoding.session.ProjectRecord;
import com.company.aicoding.session.ProjectStore;
import com.formdev.flatlaf.util.UIScale;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import com.company.aicoding.config.ModelConnectionHistory;
import javax.swing.DefaultListModel;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.DropMode;
import javax.swing.InputMap;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.ButtonGroup;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.JTree;
import javax.swing.SwingWorker;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.JMenuItem;
import javax.swing.ListSelectionModel;
import javax.swing.ListCellRenderer;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.event.TreeSelectionEvent;
import javax.swing.event.TreeSelectionListener;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Container;
import javax.swing.text.AttributeSet;
import java.util.Arrays;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import java.awt.GridLayout;
import java.awt.GridBagLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainFrame extends JFrame {
    private final List<JButton> accountButtons = new ArrayList<JButton>();
    private AccountPage accountPage;
    private String loginReturnCard = "projects";
    private static final Color APP_BACKGROUND = WorkspaceTheme.SIDEBAR;
    private static final Color PANEL_BACKGROUND = new Color(255, 255, 255);
    private static final Color PANEL_SUBTLE_BACKGROUND = new Color(245, 246, 248);
    private static final Color BORDER_COLOR = new Color(224, 228, 234);
    private static final Color TEXT_COLOR = new Color(35, 40, 48);
    private static final Color MUTED_TEXT_COLOR = new Color(111, 120, 133);
    private static final Color HEADER_BACKGROUND = new Color(255, 255, 255);
    private static final Color PRIMARY_COLOR = new Color(39, 91, 207);
    private static final Color SELECTED_BACKGROUND = new Color(231, 237, 246);
    private static final String LIVE_OUTPUT_EVENT = "\u0001LIVE:";
    private static final String THINKING_OUTPUT_EVENT = "\u0001THINK:";
    private static final String RESPONSE_PREVIEW_EVENT = "\u0001PREVIEW:";
    private static final String DATABASE_CONVERSATION_SCOPE = "database-mode";
    private final Set<String> expandedExecutionProcesses = new HashSet<String>();

    private final MessageAttachmentTray codingAttachments = new MessageAttachmentTray();
    private final MessageAttachmentTray databaseAttachments = new MessageAttachmentTray();
    private JCheckBox codingThinkingBox;
    private JCheckBox databaseThinkingBox;
    private AppConfig config;
    private final ProjectScanner projectScanner = new ProjectScanner();
    private final ProjectFileService projectFileService = new ProjectFileService();
    private final SvnTemplateProjectService svnTemplateProjectService = new SvnTemplateProjectService();
    private final ProjectStore projectStore = new ProjectStore();
    private final ProjectAgentTools agentTools = new ProjectAgentTools(200000L);
    private final AgentToolRegistry agentToolRegistry = new AgentToolRegistry(agentTools);
    private final com.company.aicoding.agent.LocalCommandExecutor commandExecutor = new com.company.aicoding.agent.LocalCommandExecutor(true);
    private final TerminalDock terminalDock=new TerminalDock(commandExecutor);
    private OfficePreviewPanel officePreview;
    private JPanel officeContainer;
    private JSplitPane officeSplit;
    private boolean previewDismissed;
    private String officeTemplate="";
    private final java.util.Set<String> selectedSkills=new java.util.LinkedHashSet<String>();
    private boolean mcpEnabled;
    private final com.company.aicoding.agent.LocalCommandExecutor interactiveExecutor=new com.company.aicoding.agent.LocalCommandExecutor(true);
    private final java.util.Set<String> interactiveSessions=java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String,Boolean>());
    private final BackupService backupService = new BackupService();
    private final AuditLogger auditLogger = AuditLogger.getDefault();
    private final ErrorLogger errorLogger = ErrorLogger.getDefault();

    private CardLayout cardLayout;
    private JPanel cardPanel;
    private String activeCard = "projects";
    private String databaseReturnCard = "projects";
    private DefaultListModel<ProjectRecord> projectListModel;
    private JList<ProjectRecord> projectList;
    private ProjectRecord currentProject;
    private ConversationRecord currentConversation;
    private List<ConversationMessage> conversationMessages = new ArrayList<ConversationMessage>();
    private String conversationSummary = "";
    private String liveOutputMarkdown = "";
    private List<ConversationRecord> availableConversations = new ArrayList<ConversationRecord>();
    private List<ConversationMessage> databaseConversationMessages = new ArrayList<ConversationMessage>();
    private String databaseConversationSummary = "";
    private DatabaseSessionState databaseSessionState = new DatabaseSessionState();
    private ConversationRecord currentDatabaseConversation;
    private List<ConversationRecord> availableDatabaseConversations = new ArrayList<ConversationRecord>();
    private List<File> databaseArtifacts = new ArrayList<File>();
    private String databaseLastSql = "";
    private String databaseLastRawResult = "";
    private DatabaseCatalog databaseObjectCatalog;

    private File projectRoot;
    private JTree fileTree;
    private DefaultTreeModel treeModel;
    private JLabel projectLabel;
    private JLabel statusLabel;
    private JTextArea requirementArea;

    private JTextPane conversationArea;
    private JTextPane traceArea;
    private JTextPane liveOutputArea;
    private JTextArea terminalArea;
    private JTabbedPane activityTabs;
    private JPanel conversationPanel;
    private JTextPane databaseConversationArea;
    private JTextPane databaseTraceArea;
    private JTextPane databaseLiveOutputArea;
    private JTextArea databaseRequirementArea;
    private JTextPane databaseSqlPreviewArea;
    private JTextPane databaseResultPreviewArea;
    private DatabaseTablePreview databaseTablePreview;
    private WorkspaceSplitPane databasePreviewPane;
    private JPanel databaseArtifactActionsPanel;
    private JTree databaseObjectTree;
    private DefaultTreeModel databaseObjectTreeModel;
    private JTextField databaseObjectSearchField;
    private JButton databaseArtifactButton;
    private JButton databaseConversationListButton;
    private JButton databaseSendButton;
    private JLabel databaseConnectionLabel;
    private JSplitPane workspaceVerticalSplitPane;
    private JPanel editorPreviewPanel;
    private FoldableCodePane originalArea;
    private JComboBox<AiFileChange> changeComboBox;
    private JComboBox<String> modeComboBox;
    private JLabel editorFileLabel;
    private JButton saveFileButton;
    private JButton applyInlineButton;
    private JButton applyAllInlineButton;
    private JButton discardInlineButton;
    private JButton generateButton;
    private JButton applyButton;
    private JButton restoreButton;
    private JButton newFolderButton;
    private JButton newFileButton;
    private JButton refreshButton;
    private JButton attachmentButton;
    private JButton messageAttachmentButton;
    private JButton conversationListButton;
    private JButton projectHomeButton;
    private JButton sendButton;
    private ContextUsageButton codingContextButton, databaseContextButton;
    private final Map<String, RequestContextManager.Usage> contextUsage = new HashMap<>();
    private final Map<String, Long> contextCheckpoints = new HashMap<>();
    private final Map<String, String> compactedContexts = new HashMap<>();
    private final Set<String> compactingContexts = new HashSet<>();
    private SwingWorker<?, ?> currentWorker;
    private javax.swing.Timer busyTimer;
    private int busyTimerTicks = 0;
    private File clipboardFile;
    private boolean clipboardCut;
    private EditableFile currentEditableFile;

    private AiChangeResponse currentResponse;
    private List<SelectedFile> lastSelectedFiles = new ArrayList<SelectedFile>();

    private static class AutoResult {
        private final String answer;
        private final AiChangeResponse response;
        private final List<SelectedFile> selectedFiles;
        private final List<String> agentSteps;
        private final List<AgentTraceStep> agentTrace;

        private AutoResult(String answer, AiChangeResponse response, List<SelectedFile> selectedFiles,
                           List<String> agentSteps, List<AgentTraceStep> agentTrace) {
            this.answer = answer;
            this.response = response;
            this.selectedFiles = selectedFiles;
            this.agentSteps = agentSteps == null ? new ArrayList<String>() : agentSteps;
            this.agentTrace = agentTrace == null ? new ArrayList<AgentTraceStep>() : agentTrace;
        }

        private static AutoResult answer(String answer) {
            return answer(answer, new ArrayList<String>());
        }

        private static AutoResult answer(String answer, List<String> agentSteps) {
            return answer(answer, agentSteps, new ArrayList<AgentTraceStep>());
        }

        private static AutoResult answer(String answer, List<String> agentSteps, List<AgentTraceStep> agentTrace) {
            return new AutoResult(answer, null, new ArrayList<SelectedFile>(), agentSteps, agentTrace);
        }

        private static AutoResult changes(AiChangeResponse response, List<SelectedFile> selectedFiles) {
            return changes(response, selectedFiles, new ArrayList<String>());
        }

        private static AutoResult changes(AiChangeResponse response, List<SelectedFile> selectedFiles,
                                          List<String> agentSteps) {
            return changes(response, selectedFiles, agentSteps, new ArrayList<AgentTraceStep>());
        }

        private static AutoResult changes(AiChangeResponse response, List<SelectedFile> selectedFiles,
                                          List<String> agentSteps, List<AgentTraceStep> agentTrace) {
            return new AutoResult(null, response, selectedFiles, agentSteps, agentTrace);
        }

        private boolean hasChanges() {
            return response != null;
        }
    }

    // Each cached workspace owns its complete UI/controller state and worker. Only its
    // content pane is mounted in the single visible application window.
    static final Color INTERRUPT_COLOR = new Color(220, 53, 69);
    private static MainFrame applicationHost,visibleWorkspace;
    private static final java.util.Map<String,MainFrame> conversationWorkspaces=new java.util.LinkedHashMap<>();
    private static final java.util.Set<String> unreadConversations=new java.util.HashSet<>();
    private java.awt.Container workspaceContent;private boolean loadingWorkspace;
    static boolean conversationUnread(String id){return unreadConversations.contains(id);}
    static boolean conversationRunning(String id){for(MainFrame view:conversationWorkspaces.values())if(view.currentConversation!=null&&view.currentConversation.getId().equals(id))return view.currentWorker!=null&&!view.currentWorker.isDone();return false;}
    private boolean anyConversationRunning(){for(MainFrame view:conversationWorkspaces.values())if(view.currentWorker!=null&&!view.currentWorker.isDone())return true;return currentWorker!=null&&!currentWorker.isDone();}
    private String workspaceMode="office";
    private boolean workspaceModeInitialized;
    private JButton sidebarSwitchButton,newCodingTaskButton;
    private static MainFrame databaseWorkspace;
    private static MainFrame databaseReturnWorkspace;
    private String workspaceKey(){return currentProject==null||currentConversation==null?null:currentProject.getId()+"/"+currentConversation.getId();}
    private void activateConversation(ProjectRecord project,ConversationRecord chat){
        MainFrame source=visibleWorkspace==null?this:visibleWorkspace;
        if(chat != null && (project.getId()+"/"+chat.getId()).equals(source.workspaceKey())){unreadConversations.remove(chat.getId());source.cardLayout.show(source.cardPanel,"workspace");source.activeCard="workspace";source.applyWorkspaceMode();source.refreshAssistantSidebar();return;}
        if(source.officePreview!=null&&!source.officePreview.confirmDiscard())return;
        String oldKey = source.workspaceKey();
        if (oldKey != null) conversationWorkspaces.put(oldKey, source);
        String key = chat == null ? null : project.getId() + "/" + chat.getId();
        MainFrame target = key == null ? null : conversationWorkspaces.get(key);
        boolean newlyOpened = target == null;
        if (newlyOpened) {
            target = source.currentProject == null && source.currentWorker == null ? source : new MainFrame(source.config);
            target.currentProject = project;
            target.currentConversation = chat;
            target.projectRoot = new File(project.getPath()).getAbsoluteFile();
            target.projectLabel.setText(target.projectStore.isRecentProject(project)
                    ? "最近" : "项目路径：" + target.projectRoot.getAbsolutePath());
            target.projectLabel.setToolTipText(target.projectRoot.getAbsolutePath());
            target.refreshConversationList(target.projectStore.loadStartedConversations(project.getId()), chat == null ? null : chat.getId());
            target.selectedSkills.clear();
            target.officeTemplate = "";
            target.mcpEnabled = false;
            target.loadExtensionChoices();
            target.loadCurrentConversation();
            target.setBusy(false, null);
            if (key != null) conversationWorkspaces.put(key, target);
        }
        target.workspaceMode = source.workspaceMode;
        visibleWorkspace = target;
        if (chat != null) unreadConversations.remove(chat.getId());
        target.cardLayout.show(target.cardPanel, "workspace");
        target.activeCard = "workspace";
        applicationHost.setContentPane(target.workspaceContent);
        target.applyWorkspaceMode();
        if (newlyOpened) target.updateConversationArea();
        target.refreshAssistantSidebar();
        applicationHost.revalidate();
        applicationHost.repaint();
        com.company.aicoding.account.UsageTracker.setWorkspace(target.workspaceMode.equals("office")?"office":"workspace");
    }
    private void startConversationIn(ProjectRecord project){MainFrame source=visibleWorkspace==null?this:visibleWorkspace;source.startConversationIn(project,source.workspaceMode);}
    private void startConversationIn(ProjectRecord project, String requestedMode) {
        try {
            if (project == null) project = projectStore.recentProject();
            workspaceMode = requestedMode;
            if (currentConversation == null && currentProject != null
                    && currentProject.getId().equals(project.getId()) && this == visibleWorkspace) {
                cardLayout.show(cardPanel, "workspace");
                activeCard = "workspace";
                applyWorkspaceMode();
            } else {
                activateConversation(project, null);
            }
            MainFrame active = visibleWorkspace;
            if (active != null && active.currentConversation == null) active.requirementArea.requestFocusInWindow();
        } catch (IOException ex) {
            showError("无法打开新对话", ex);
        }
    }
    static void moveSidebarConversation(ProjectStore store, String sourceId, String conversationId,
                                        ProjectRecord destination) throws IOException {
        if (sourceId.equals(destination.getId())) return;
        File destinationRoot = new File(destination.getPath()).getAbsoluteFile();
        if (!destinationRoot.isDirectory()) throw new IOException("目标项目的本地目录不存在。");
        String oldKey = sourceId + "/" + conversationId;
        MainFrame workspace = conversationWorkspaces.get(oldKey);
        if (conversationRunning(conversationId) || DesktopMascot.isConversationRunning(conversationId)
                || (workspace != null && (workspace.currentWorker != null || workspace.codingAttachments.isImporting()))) {
            throw new IOException("请等待当前对话任务结束后再移动。");
        }
        if (workspace != null && workspace.officePreview != null && !workspace.officePreview.confirmDiscard()) return;

        ConversationRecord moved = store.moveConversation(sourceId, conversationId, destination.getId());
        DesktopMascot.conversationMoved(conversationId, destination);
        if (workspace != null) {
            conversationWorkspaces.remove(oldKey);
            workspace.currentProject = destination;
            workspace.currentConversation = moved;
            workspace.commandExecutor.stopAllSessions();
            workspace.interactiveExecutor.stopAllSessions();
            workspace.terminalDock.clear();
            workspace.projectRoot = destinationRoot;
            workspace.projectLabel.setText(store.isRecentProject(destination)
                    ? "最近" : "项目路径：" + workspace.projectRoot.getAbsolutePath());
            workspace.projectLabel.setToolTipText(workspace.projectRoot.getAbsolutePath());
            List<File> attachments = workspace.codingAttachments.takeForSend();
            workspace.codingAttachments.setScope(workspace.workspaceKey());
            workspace.codingAttachments.restore(workspace.workspaceKey(), attachments);
            workspace.setTreeRoot(new FileNode(destinationRoot, destinationRoot.getName(), true));
            workspace.officePreview.clear();
            workspace.officeContainer.setVisible(false);
            workspace.officeSplit.setDividerSize(0);
            workspace.refreshConversationList(store.loadStartedConversations(destination.getId()), moved.getId());
            conversationWorkspaces.put(workspace.workspaceKey(), workspace);
            workspace.sidebarScannedRoot = null;
            workspace.showProjectSidebar(workspace.showingProjectFiles, true);
        }
    }

    static void saveTemporaryMessage(ProjectStore store, String projectId, String conversationId,
                                     ConversationMessage message) throws IOException {
        MainFrame workspace = conversationWorkspaces.get(projectId + "/" + conversationId);
        List<ConversationMessage> saved = workspace == null
                ? store.loadConversation(projectId, conversationId) : workspace.historyMessagesForPersistence();
        boolean alreadySaved = saved.stream().anyMatch(existing -> existing.getTimestamp() == message.getTimestamp()
                && java.util.Objects.equals(existing.getRole(), message.getRole())
                && java.util.Objects.equals(existing.getContent(), message.getContent()));
        if (!alreadySaved) saved.add(message);
        store.saveConversation(projectId, conversationId, saved);
        if (workspace != null && !alreadySaved) {
            workspace.conversationMessages.add(message);
            if (workspace == visibleWorkspace) workspace.updateConversationArea();
        }
        MainFrame active = visibleWorkspace;
        if (active != null && active.assistantSidebar != null) active.assistantSidebar.refresh(true);
    }

    private List<ConversationRecord> modeConversations(String projectId) {
        return projectStore.loadStartedConversations(projectId);
    }
    private void switchAssistantMode(String mode){
        MainFrame source=visibleWorkspace==null?this:visibleWorkspace;
        if("database".equals(source.activeCard)&&databaseReturnWorkspace!=null){source=databaseReturnWorkspace;visibleWorkspace=source;applicationHost.setContentPane(source.workspaceContent);applicationHost.revalidate();applicationHost.repaint();}
        if(mode.equals(source.workspaceMode)){source.cardLayout.show(source.cardPanel,"workspace");source.activeCard="workspace";source.applyWorkspaceMode();return;}
        if(source.currentProject==null||source.currentConversation==null){String draft=source.requirementArea.getText();source.workspaceMode=mode;source.startConversationIn(source.currentProject,mode);source=visibleWorkspace;if(source!=null)source.requirementArea.setText(draft);return;}
        source.workspaceMode=mode;source.cardLayout.show(source.cardPanel,"workspace");source.activeCard="workspace";source.applyWorkspaceMode();source.updateConversationArea();source.refreshAssistantSidebar();
    }
    private void applyWorkspaceMode(){
        if(assistantSidebar!=null)assistantSidebar.refresh(true);
        updateDraftProjectButton();
        showProjectSidebar(!"office".equals(workspaceMode));
        if(conversationListButton!=null)conversationListButton.setVisible(conversationListButton.isEnabled());
        if(projectHomeButton!=null)projectHomeButton.setEnabled(!"office".equals(workspaceMode));
        if(newCodingTaskButton!=null)newCodingTaskButton.setVisible(false);
        refreshModeButtons(cardPanel);
        refreshComposerLayouts(conversationArea);
        if(!workspaceModeInitialized){previewDismissed=true;setOfficeVisible(false);}workspaceModeInitialized=true;
        com.company.aicoding.account.UsageTracker.setWorkspace("office".equals(workspaceMode)?"office":"workspace");
    }

    private File sidebarScannedRoot, sidebarPendingRoot;

    private void showProjectSidebar(boolean files) {
        showProjectSidebar(files, false);
    }

    private void showProjectSidebar(boolean files, boolean refresh) {
        showingProjectFiles = files;
        if (sidebarLayout != null) sidebarLayout.show(sidebarCards, files ? "files" : "history");
        if (sidebarSwitchButton != null) sidebarSwitchButton.setText(files ? "返回对话" : "当前目录");
        File root = projectRoot;
        if (!files || root == null || (!refresh && root.equals(sidebarScannedRoot)) || root.equals(sidebarPendingRoot)) return;
        Set<String> expandedPaths = root.equals(sidebarScannedRoot)
                ? snapshotExpandedTreePaths(null) : java.util.Collections.emptySet();
        sidebarPendingRoot = root;
        new SwingWorker<FileNode, Void>() {
            protected FileNode doInBackground() throws Exception { return projectScanner.scan(root); }
            protected void done() {
                if (root.equals(sidebarPendingRoot)) sidebarPendingRoot = null;
                if (!root.equals(projectRoot)) return;
                try {
                    setTreeRoot(get());
                    sidebarScannedRoot = root;
                } catch (Exception ex) {
                    setStatus("扫描当前目录失败，请点击刷新重试。");
                }
            }
        }.execute();
    }

    private JButton modeMenu(JButton... modes) {
        JButton trigger = new JButton("切换模式");
        styleHeaderButton(trigger);
        trigger.setIcon(new com.formdev.flatlaf.icons.FlatTreeExpandedIcon());
        trigger.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        trigger.addActionListener(event -> {
            JPopupMenu menu = new JPopupMenu();
            String active = activeModeName();
            for (JButton mode : modes) {
                JRadioButtonMenuItem item = new JRadioButtonMenuItem(mode.getText(), active.equals(mode.getText()));
                item.setEnabled(mode.isEnabled());
                item.addActionListener(click -> mode.doClick());
                menu.add(item);
            }
            menu.show(trigger, 0, trigger.getHeight());
        });
        trigger.putClientProperty("modeMenu", Boolean.TRUE);
        trigger.setText(activeModeName());
        return trigger;
    }

    private String activeModeName() {
        return "database".equals(activeCard) ? "数据库模式" : "office".equals(workspaceMode) ? "办公模式" : "智码模式";
    }

    private void refreshModeButtons(Container container) {
        String selected = activeModeName();
        for (Component component : container.getComponents()) {
            if (component instanceof JButton) {
                JButton button = (JButton)component;
                if (Boolean.TRUE.equals(button.getClientProperty("modeMenu"))) {
                    button.setText(selected);
                    continue;
                }
                if (!Boolean.TRUE.equals(button.getClientProperty("welcomeModeButton"))
                        && Arrays.asList("智码模式", "办公模式", "数据库模式").contains(button.getText())) {
                    this.styleHeaderButton(button);
                    button.setFont(button.getFont().deriveFont(selected.equals(button.getText()) ? 1 : 0));
                    button.setBackground(selected.equals(button.getText()) ? new Color(232, 239, 255) : PANEL_BACKGROUND);
                }
            }
            if (!(component instanceof Container)) continue;
            this.refreshModeButtons((Container)component);
        }
    }
    private JButton officeModeButton(){JButton button=new JButton("办公模式");styleHeaderButton(button);button.addActionListener(e->switchAssistantMode("office"));return button;}

    public MainFrame(AppConfig config) {
        super("东曜·灵犀 " + com.company.aicoding.update.BuildInfo.VERSION);
        if (applicationHost == null) {
            applicationHost = this;
            visibleWorkspace = this;
            WindowsSelectionToolbar.start(this, () -> visibleWorkspace.config);
            addWindowStateListener(event -> DesktopMascot.hostMinimized(() -> visibleWorkspace.config,
                    (event.getNewState() & java.awt.Frame.ICONIFIED) != 0));
        }
        this.config = config;
        loadExtensionChoices();
        initUi();workspaceContent=getContentPane();
    }

    private void initUi() {
        this.setDefaultCloseOperation(3);
        installWindowIcon(this);
        if (javax.swing.UIManager.getLookAndFeel() instanceof com.formdev.flatlaf.FlatLaf) {
            getRootPane().putClientProperty(com.formdev.flatlaf.FlatClientProperties.TITLE_BAR_SHOW_ICON, false);
            getRootPane().putClientProperty(com.formdev.flatlaf.FlatClientProperties.USE_WINDOW_DECORATIONS, true);
        }
        this.installTerminalCleanup();
        java.awt.Rectangle area = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int margin = UIScale.scale(12);
        int usableWidth = Math.max(1, area.width - margin * 2);
        int usableHeight = Math.max(1, area.height - margin * 2);
        int width = Math.min(UIScale.scale(1280), usableWidth);
        int height = Math.min(UIScale.scale(820), usableHeight);
        setMinimumSize(new Dimension(Math.min(UIScale.scale(1060), width), Math.min(UIScale.scale(680), height)));
        setBounds(area.x + (area.width - width) / 2, area.y + (area.height - height) / 2, width, height);
        JPanel workspacePanel = new JPanel(new BorderLayout());
        workspacePanel.setBackground(APP_BACKGROUND);
        JPanel topPanel = new JPanel(new BorderLayout(16, 8));
        topPanel.setBackground(HEADER_BACKGROUND);
        topPanel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR), BorderFactory.createEmptyBorder(10, 18, 10, 18)));
        JPanel buttonPanel = new JPanel(new FlowLayout(0, 6, 0));
        buttonPanel.setOpaque(false);
        projectHomeButton = new JButton("项目列表");
        projectHomeButton.setEnabled(!"office".equals(workspaceMode));
        projectHomeButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.showProjectHome();
            }
        });
        this.newFolderButton = this.createIconButton("新建文件夹", UIManager.getIcon("FileChooser.newFolderIcon"), UIManager.getIcon("FileView.directoryIcon"), "夹");
        this.newFolderButton.setEnabled(false);
        this.newFolderButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.createFolder();
            }
        });
        this.newFileButton = this.createIconButton("新建文件", UIManager.getIcon("FileView.fileIcon"), null, "文");
        this.newFileButton.setEnabled(false);
        this.newFileButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.createFile();
            }
        });
        this.refreshButton = new JButton("刷新");
        this.refreshButton.setEnabled(false);
        this.refreshButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.refreshProject();
            }
        });
        this.attachmentButton = new JButton("附件");
        this.attachmentButton.setToolTipText("添加本次消息附件");
        this.attachmentButton.setEnabled(false);
        this.attachmentButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.importAttachments();
            }
        });
        this.generateButton = new JButton("发送需求");
        this.generateButton.setVisible(false);
        this.applyButton = new JButton("确认写入");
        this.applyButton.setVisible(false);
        this.restoreButton = new JButton("恢复当前文件备份");
        this.restoreButton.setEnabled(false);
        this.restoreButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.restoreCurrentBackup();
            }
        });
        JButton settingsButton = new JButton("设置");
        settingsButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.openSettings();
            }
        });
        JButton backupManagerButton = new JButton("备份管理");
        backupManagerButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.openBackupManager();
            }
        });
        this.conversationListButton = new JButton("对话列表");
        this.conversationListButton.setEnabled(false);
        this.conversationListButton.setToolTipText("切换、新建、删除对话，或打开回收站");
        this.conversationListButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.showConversationListMenu();
            }
        });
        this.styleHeaderButton(projectHomeButton);
        this.styleHeaderButton(settingsButton);
        this.styleHeaderButton(backupManagerButton);
        this.styleHeaderButton(this.restoreButton);
        this.styleHeaderButton(this.conversationListButton);
        buttonPanel.add(this.conversationListButton);
        sidebarSwitchButton = new JButton("当前目录");
        this.styleHeaderButton(sidebarSwitchButton);
        sidebarSwitchButton.addActionListener(e -> {
            if (showingProjectFiles) {
                showProjectSidebar(false);
            } else {
                switchAssistantMode("coding");
                MainFrame target = visibleWorkspace == null ? this : visibleWorkspace;
                target.showProjectSidebar(true, true);
            }
        });
        buttonPanel.add(sidebarSwitchButton);
        this.conversationListButton.setVisible(false);
        this.newCodingTaskButton = new JButton("新任务", new SidebarIcon(0));
        this.styleHeaderButton(this.newCodingTaskButton);
        this.newCodingTaskButton.addActionListener(e -> this.startConversationIn(this.currentProject));
        buttonPanel.add(this.newCodingTaskButton);
        buttonPanel.add(projectHomeButton);
        buttonPanel.add(settingsButton);
        JButton backups = new JButton("备份");
        styleHeaderButton(backups);
        backups.addActionListener(event -> {
            JPopupMenu menu = new JPopupMenu();
            for (JButton source : new JButton[]{backupManagerButton, restoreButton}) {
                JMenuItem item = new JMenuItem(source.getText());
                item.setEnabled(source.isEnabled());
                item.addActionListener(click -> source.doClick());
                menu.add(item);
            }
            menu.show(backups, 0, backups.getHeight());
        });
        buttonPanel.add(backups);
        for (JButton contextual : new JButton[]{projectHomeButton, conversationListButton}) {
            contextual.setVisible(contextual.isEnabled());
            contextual.addPropertyChangeListener("enabled", event -> contextual.setVisible(contextual.isEnabled()));
        }
        JButton databaseButton = new JButton("数据库模式");
        JButton codeModeButton = new JButton("智码模式");
        this.stylePrimaryButton(codeModeButton);
        this.styleHeaderButton(databaseButton);
        databaseButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.showDatabaseWorkspace();
            }
        });
        JPanel modeAnchorPanel = new JPanel(new FlowLayout(2, 6, 0));
        modeAnchorPanel.setOpaque(false);
        if (codeModeButton.getActionListeners().length == 0) {
            codeModeButton.addActionListener(e -> this.switchAssistantMode("coding"));
        }
        modeAnchorPanel.add(modeMenu(officeModeButton(), codeModeButton, databaseButton));
        modeAnchorPanel.add(this.createAccountButton());
        this.projectLabel = new JLabel("未选择项目");
        this.projectLabel.setForeground(MUTED_TEXT_COLOR);
        this.projectLabel.setHorizontalAlignment(4);
        topPanel.add(workspaceBrand(), BorderLayout.WEST);
        topPanel.add((Component)buttonPanel, "Center");
        topPanel.add((Component)modeAnchorPanel, "East");
        this.fileTree = new JTree(new DefaultMutableTreeNode("未选择项目"));
        this.fileTree.setCellRenderer(new CheckBoxTreeRenderer());
        this.fileTree.setRootVisible(true);
        this.fileTree.setDragEnabled(true);
        this.fileTree.setDropMode(DropMode.ON);
        this.fileTree.setTransferHandler(new ProjectTreeTransferHandler());
        this.installTreeKeyboardActions();
        this.fileTree.addMouseListener(new MouseAdapter(){

            @Override
            public void mouseClicked(MouseEvent e) {
                TreePath path = MainFrame.this.fileTree.getPathForLocation(e.getX(), e.getY());
                if (path == null) {
                    return;
                }
                if (e.getButton() == 3 || e.isPopupTrigger()) {
                    MainFrame.this.selectTreePath(path);
                    MainFrame.this.showTreeMenu(e.getX(), e.getY());
                    return;
                }
                if (e.getClickCount() >= 2) {
                    MainFrame.this.openFileEditor(path);
                } else {
                    MainFrame.this.toggleNode(path);
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                MainFrame.this.maybeShowTreeMenu(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                MainFrame.this.maybeShowTreeMenu(e);
            }
        });
        this.fileTree.addTreeSelectionListener(new TreeSelectionListener(){

            @Override
            public void valueChanged(TreeSelectionEvent e) {
                MainFrame.this.showSelectedFilePreview();
            }
        });
        JSplitPane mainSplitPane = new JSplitPane(1, this.buildAssistantSidebar(), this.buildRightPanel());
        mainSplitPane.setDividerLocation(UIScale.scale(276));
        this.styleSplitPane(mainSplitPane);
        this.statusLabel = new JLabel("就绪");
        this.statusLabel.setForeground(MUTED_TEXT_COLOR);
        this.statusLabel.setBackground(PANEL_BACKGROUND);
        this.statusLabel.setOpaque(true);
        this.statusLabel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COLOR), BorderFactory.createEmptyBorder(6, 12, 7, 12)));
        JPanel statusPanel = new JPanel(new BorderLayout(12, 0));
        statusPanel.setBackground(PANEL_BACKGROUND);
        statusPanel.add((Component)this.statusLabel, "Center");
        statusPanel.add((Component)this.projectLabel, "East");
        workspacePanel.add((Component)topPanel, "North");
        this.officeContainer = new JPanel(new BorderLayout());
        this.officePreview = new OfficePreviewPanel(() -> {
            this.previewDismissed = true;
            this.setOfficeVisible(false);
        });
        this.officePreview.setOpenRequest(file -> this.openOfficePreview((File)file, true));
        this.officeContainer.add(this.officePreview);
        this.officeContainer.setVisible(false);
        this.officeSplit = new JSplitPane(1, mainSplitPane, this.officeContainer);
        this.officeSplit.setResizeWeight(0.65);
        this.officeSplit.setDividerSize(0);
        JPanel center = new JPanel(new BorderLayout());
        center.add((Component)this.officeSplit, "Center");
        JPanel terminalSection = new JPanel(new BorderLayout());
        JPanel dockActions = new JPanel(new FlowLayout(0, 6, 0));
        JButton terminalToggle = new JButton("终端");
        JButton previewToggle = new JButton("文档预览");
        this.styleHeaderButton(terminalToggle);
        this.styleHeaderButton(previewToggle);
        dockActions.add(terminalToggle);
        dockActions.add(previewToggle);
        int workspaceBottomHeight = dockActions.getPreferredSize().height + statusPanel.getPreferredSize().height;
        terminalSection.add((Component)dockActions, "North");
        terminalSection.add((Component)this.terminalDock, "Center");
        this.terminalDock.setVisible(false);
        terminalToggle.addActionListener(e -> {
            this.terminalDock.setVisible(!this.terminalDock.isVisible());
            center.revalidate();
        });
        previewToggle.addActionListener(e -> {
            boolean show;
            boolean bl = show = !this.officeContainer.isVisible();
            if (!show && !this.officePreview.confirmDiscard()) {
                return;
            }
            this.previewDismissed = !show;
            this.setOfficeVisible(show);
        });
        previewToggle.setTransferHandler(this.officePreview.getTransferHandler());
        previewToggle.setToolTipText("点击展开，也可把文件拖到此按钮打开预览");
        center.add((Component)terminalSection, "South");
        workspacePanel.add((Component)center, "Center");
        workspacePanel.add((Component)statusPanel, "South");
        this.cardLayout = new CardLayout();
        this.cardPanel = new JPanel(this.cardLayout);
        this.accountPage = new AccountPage(this, this::acceptAccount, this::returnFromLogin);
        this.cardPanel.add((Component)this.accountPage, "login");
        this.cardPanel.add((Component)this.buildProjectHomePanel(), "projects");
        this.cardPanel.add((Component)workspacePanel, "workspace");
        this.cardPanel.add((Component)this.buildDatabaseWorkspacePanel(workspaceBottomHeight), "database");
        this.add((Component)this.cardPanel, "Center");
        this.refreshProjectList();
        this.showProjectHome();
    }

    static ImageIcon brandIcon(String name, int width, int height) {
        java.net.URL resource = MainFrame.class.getResource("/icons/" + name);
        if (resource == null) return null;
        ImageIcon source = new ImageIcon(resource);
        double scale = Math.min(UIScale.scale(width) / (double) source.getIconWidth(),
                UIScale.scale(height) / (double) source.getIconHeight());
        return new ImageIcon(source.getImage().getScaledInstance(
                Math.max(1, (int) Math.round(source.getIconWidth() * scale)),
                Math.max(1, (int) Math.round(source.getIconHeight() * scale)), java.awt.Image.SCALE_SMOOTH));
    }

    static void installWindowIcon(java.awt.Window window) {
        try {
            java.awt.Image applicationLogo = ImageIO.read(MainFrame.class.getResource("/icons/dongyao-lingxi.png"));
            List<java.awt.Image> icons = new ArrayList<>();
            for (int size : new int[]{16, 24, 32, 48, 64, 128}) {
                java.awt.image.BufferedImage icon = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D graphics = icon.createGraphics();
                try {
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    graphics.drawImage(applicationLogo, 0, 0, size, size, null);
                } finally {
                    graphics.dispose();
                }
                icons.add(icon);
            }
            window.setIconImages(icons);
        } catch (Exception ignored) {
            // Keep the default Java icon if the packaged resource is unavailable.
        }
    }

    private void finishExitStep(String step,Runnable action){
        try{action.run();}catch(RuntimeException|LinkageError error){
            try{auditLogger.log("exit_cleanup_failed","step="+step+", type="+error.getClass().getName());}catch(RuntimeException|LinkageError ignored){}
        }
    }

    private void installTerminalCleanup() {
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                java.util.Set<MainFrame> workspaces=new java.util.LinkedHashSet<>(conversationWorkspaces.values());workspaces.add(visibleWorkspace==null?MainFrame.this:visibleWorkspace);
                boolean running=false;for(MainFrame view:workspaces)if(view.currentWorker!=null&&!view.currentWorker.isDone())running=true;
                if(running&&JOptionPane.showConfirmDialog(applicationHost,"仍有对话在运行。退出将中断全部任务，是否退出？","退出",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION){setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);return;}
                for(MainFrame view:workspaces){if(view.officePreview!=null&&!view.officePreview.confirmDiscard()){setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);return;}}
                if(!com.company.aicoding.update.UpdateController.beforeExit(applicationHost)){setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);return;}
                for(MainFrame view:workspaces){
                    finishExitStep("cancel_task",()->{if(view.currentWorker!=null)view.currentWorker.cancel(true);});
                    finishExitStep("save_conversation",view::saveConversationState);
                    finishExitStep("stop_commands",view.commandExecutor::stopAllSessions);
                    finishExitStep("stop_interactive",view.interactiveExecutor::stopAllSessions);
                    finishExitStep("close_extensions",view.agentToolRegistry::closeExtensions);
                }
                // Closing the application no longer uses the retired tray component.
                finishExitStep("unregister_screenshot",ScreenshotHotkey::close);
                setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            }
        });
        // Message attachments are retained outside projects; never recursively delete
        // a user's project folder merely because its name matches a legacy attachment folder.
    }

    private JPanel buildProjectHomePanel() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBackground(APP_BACKGROUND);
        panel.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));

        JPanel header = createCardPanel();
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        JLabel title = new JLabel("项目工作台");
        title.setFont(title.getFont().deriveFont(Font.BOLD, uiFontSize(23)));
        title.setForeground(TEXT_COLOR);
        JLabel subtitle = new JLabel("选择一个本地项目，开始对话、编写代码和审阅 AI 修改。 ");
        subtitle.setForeground(MUTED_TEXT_COLOR);
        JPanel titlePanel = new JPanel(new BorderLayout(0, 4));
        titlePanel.setOpaque(false);
        titlePanel.add(title, BorderLayout.NORTH);
        titlePanel.add(subtitle, BorderLayout.SOUTH);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton openButton = new JButton("打开本地项目");
        styleToolbarButton(openButton);
        openButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                chooseProject();
            }
        });
        JButton createButton = new JButton("新建项目");
        stylePrimaryButton(createButton);
        createButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                createProject();
            }
        });
        actions.add(openButton);
        actions.add(createButton);
        actions.add(createAccountButton());
        JButton databaseButton = new JButton("数据库模式");
        stylePrimaryButton(databaseButton);
        databaseButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showDatabaseWorkspace();
            }
        });
        actions.add(officeModeButton());actions.add(databaseButton);
        header.add(titlePanel, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);

        projectListModel = new DefaultListModel<ProjectRecord>();
        projectList = new JList<ProjectRecord>(projectListModel);
        projectList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        projectList.setFont(WorkspaceTheme.bodyFont());
        projectList.setCellRenderer(new ProjectListCellRenderer());
        projectList.setFixedCellHeight(UIScale.scale(78));
        projectList.setBackground(APP_BACKGROUND);
        projectList.setBorder(BorderFactory.createEmptyBorder(8, 2, 8, 2));
        projectList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() >= 2) {
                    openSelectedProject();
                }
            }
        });

        JButton enterButton = new JButton("进入项目");
        stylePrimaryButton(enterButton);
        enterButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openSelectedProject();
            }
        });
        JButton deleteProjectButton = new JButton("删除项目");
        styleToolbarButton(deleteProjectButton);
        deleteProjectButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteSelectedProject();
            }
        });
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.setOpaque(false);
        bottom.add(deleteProjectButton);
        bottom.add(enterButton);
        JScrollPane projectScrollPane = new JScrollPane(projectList);
        projectScrollPane.setBorder(BorderFactory.createEmptyBorder());
        projectScrollPane.getViewport().setBackground(APP_BACKGROUND);

        panel.add(header, BorderLayout.NORTH);
        panel.add(projectScrollPane, BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    private void refreshProjectList() {
        if (projectListModel == null) {
            return;
        }
        projectListModel.clear();
        for (ProjectRecord project : projectStore.loadProjects()) {
            if (!projectStore.isRecentProject(project)) projectListModel.addElement(project);
        }
    }

    private void showProjectHome() {
        refreshProjectList();
        cardLayout.show(cardPanel, "projects");
        activeCard = "projects";
        com.company.aicoding.account.UsageTracker.setWorkspace("workspace".equals(activeCard)&&"office".equals(workspaceMode)?"office":activeCard);
    }

    private JButton createAccountButton() {
        JButton button = new JButton(accountLabel());
        styleToolbarButton(button);
        accountButtons.add(button);
        button.setToolTipText("登录、切换账号或以游客使用；不改变本机项目与历史");
        button.addActionListener(e -> {
            if (anyConversationRunning()) {
                JOptionPane.showMessageDialog(applicationHost,"请先等待或中断当前任务，再切换账号。");return;
            }
            showLoginPage();
        });
        return button;
    }

    public void showLoginPage() {
        if (!"login".equals(activeCard)) loginReturnCard=activeCard;
        accountPage.refresh();cardLayout.show(cardPanel,"login");activeCard="login";
        com.company.aicoding.account.UsageTracker.setWorkspace("workspace".equals(activeCard)&&"office".equals(workspaceMode)?"office":activeCard);
    }

    public void resumeEmployeeLogin() {
        showLoginPage();
        accountPage.resume();
    }

    private void showMainLanding(){cardLayout.show(cardPanel,"workspace");activeCard="workspace";applyWorkspaceMode();refreshAssistantSidebar();com.company.aicoding.account.UsageTracker.setWorkspace("workspace".equals(activeCard)&&"office".equals(workspaceMode)?"office":activeCard);}
    private void returnFromLogin() {
        if("projects".equals(loginReturnCard)||loginReturnCard==null){showMainLanding();return;}
        String destination="login".equals(loginReturnCard)||loginReturnCard==null?"projects":loginReturnCard;
        cardLayout.show(cardPanel,destination);activeCard=destination;
        com.company.aicoding.account.UsageTracker.setWorkspace("workspace".equals(activeCard)&&"office".equals(workspaceMode)?"office":activeCard);
    }

    private void acceptAccount(com.company.aicoding.account.AccountClient.Session next) {
        com.company.aicoding.account.AccountClient.Session previous=com.company.aicoding.account.UsageTracker.session();
        com.company.aicoding.account.UsageTracker.use(next);
        for(JButton b:accountButtons)b.setText(accountLabel());
        returnFromLogin();
        String accountState = next.guest && next.server.isEmpty()
                ? "离线模式" : com.company.aicoding.account.UsageTracker.state();
        setStatus("当前身份："+next.displayName+"；"+accountState);
        if(previous!=null&&!previous.token.isEmpty()){
            Thread logout=new Thread(()->{try{com.company.aicoding.account.AccountClient.post(previous.server,"/api/logout",previous.token,java.util.Collections.emptyMap());}catch(IOException ignored){}},"account-logout");
            logout.setDaemon(true);logout.start();
        }
    }

    private String accountLabel() {
        com.company.aicoding.account.AccountClient.Session identity = com.company.aicoding.account.UsageTracker.session();
        return identity==null?"游客 / 登录":"账号："+oneLine(identity.displayName,10);
    }

    private void showDatabaseWorkspace() {
        MainFrame source=visibleWorkspace==null?this:visibleWorkspace;
        if(!"database".equals(source.activeCard))databaseReturnWorkspace=source;
        if(databaseWorkspace!=null&&databaseWorkspace!=this){if(source.officePreview!=null&&!source.officePreview.confirmDiscard())return;source.saveConversationState();if(source!=databaseWorkspace)databaseWorkspace.resetDatabasePreview();visibleWorkspace=databaseWorkspace;applicationHost.setContentPane(databaseWorkspace.workspaceContent);applicationHost.revalidate();applicationHost.repaint();databaseWorkspace.showDatabaseWorkspace();return;}
        databaseWorkspace=this;
        if (currentDatabaseConversation == null) initializeDatabaseConversations();
        com.company.aicoding.account.UsageTracker.record("mode_database");
        if (!"database".equals(activeCard)) {
            databaseReturnCard = activeCard;
            resetDatabasePreview();
        }
        cardLayout.show(cardPanel, "database");
        activeCard = "database";
        com.company.aicoding.account.UsageTracker.setWorkspace("workspace".equals(activeCard)&&"office".equals(workspaceMode)?"office":activeCard);
        refreshModeButtons(cardPanel);
        updateDatabaseConnectionLabel();
        updateDatabaseConversationArea();
        refreshDatabaseObjectTree(databaseObjectSearchField == null ? "" : databaseObjectSearchField.getText());
    }

    private void returnFromDatabaseWorkspace() {switchAssistantMode("coding");}

    private void updateDatabaseConnectionLabel() {
        if (databaseConnectionLabel == null) {
            return;
        }
        if (config.getDatabaseJdbcUrl().trim().length() == 0) {
            databaseConnectionLabel.setText("待配置连接");
            databaseConnectionLabel.setForeground(new Color(180, 100, 20));
        } else {
            databaseConnectionLabel.setText(config.isDatabaseEnabled() ? "已配置：可查询和修改" : "已配置：仅查询");
            databaseConnectionLabel.setForeground(config.isDatabaseEnabled()
                    ? new Color(21, 128, 61) : new Color(66, 91, 126));
        }
    }

    private void openSelectedProject() {
        ProjectRecord record = projectList.getSelectedValue();
        if (record == null) {
            JOptionPane.showMessageDialog(applicationHost, "请选择一个项目。");
            return;
        }
        openProject(record);
    }

    private void deleteSelectedProject() {
        ProjectRecord record = projectList.getSelectedValue();
        if (record == null) {
            JOptionPane.showMessageDialog(applicationHost, "请选择一个项目。");
            return;
        }
        int option = JOptionPane.showConfirmDialog(applicationHost,
                "只会从项目列表移除，并删除本软件保存的对话历史和集中备份。\n不会删除本地项目文件夹。\n确认删除项目：" + record.getName() + "？",
                "删除项目", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (option != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            int deletedBackups = backupService.deleteCentralBackups(new File(record.getPath()));
            projectStore.deleteProject(record.getId());
            if (currentProject != null && record.getId().equals(currentProject.getId())) {
                currentProject = null;
                currentConversation = null;
                projectRoot = null;
                conversationMessages = new ArrayList<ConversationMessage>();
                conversationSummary = "";
                refreshConversationList(new ArrayList<ConversationRecord>(), null);
                updateConversationArea();
                clearResult();
                projectLabel.setText("未选择项目");
                conversationListButton.setEnabled(false);
                attachmentButton.setEnabled(false);
                messageAttachmentButton.setEnabled(false);
                newFolderButton.setEnabled(false);
                newFileButton.setEnabled(false);
                refreshButton.setEnabled(false);
                fileTree.setModel(new DefaultTreeModel(new DefaultMutableTreeNode("未选择项目")));
            }
            refreshProjectList();
            setStatus("已从列表删除项目：" + record.getName() + "，清理集中备份 " + deletedBackups + " 个。");
        } catch (Exception ex) {
            showError("删除项目失败", ex);
        }
    }

    private void createProject() {
        chooseProject(true);
    }

    private void rememberTemplateUrl(String templateUrl) {
        if (templateUrl.equals(config.getDigitalDonganTemplateSvnUrl())) {
            return;
        }
        config = config.withDigitalDonganTemplateSvnUrl(templateUrl);
        try {
            config.save();
        } catch (IOException ignored) {
            // The selected value remains valid for this run even if local settings cannot be written.
        }
    }

    private void createDigitalDonganTemplateProject(final File parentDirectory, final String projectName,
                                                    final String templateUrl) {
        setStatus("正在从 SVN 导出数字东安模板，请稍候...");
        final JDialog download = new JDialog(this, "正在获取模板", false);
        JPanel downloadContent = new JPanel(new BorderLayout(0, 14));
        downloadContent.setBackground(Color.WHITE);
        downloadContent.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));
        JPanel downloadHeading = new JPanel(new GridLayout(3, 1, 0, 8));
        downloadHeading.setOpaque(false);
        JLabel downloadTitle = new JLabel("正在准备你的项目");
        downloadTitle.setFont(downloadTitle.getFont().deriveFont(Font.BOLD, (float) UIScale.scale(18)));
        downloadTitle.setForeground(new Color(30, 55, 85));
        JLabel downloadName = new JLabel(projectName);
        downloadName.setForeground(new Color(66, 91, 126));
        JLabel downloadHint = new JLabel("正在连接仓库并下载模板文件…");
        downloadHint.setForeground(new Color(111, 120, 133));
        downloadHeading.add(downloadTitle); downloadHeading.add(downloadName); downloadHeading.add(downloadHint);
        downloadContent.add(downloadHeading, BorderLayout.NORTH);
        javax.swing.JProgressBar progress = new javax.swing.JProgressBar();
        progress.setIndeterminate(true);
        progress.setStringPainted(false);
        progress.setForeground(new Color(59,130,246));
        progress.setBackground(new Color(232,239,248));
        progress.setPreferredSize(uiDimension(380, 6));
        JPanel progressRow = new JPanel(new BorderLayout());
        progressRow.setOpaque(false);
        progressRow.add(progress, BorderLayout.NORTH);
        downloadContent.add(progressRow, BorderLayout.CENTER);
        JLabel finishHint = new JLabel("下载完成后自动打开，无需额外操作");
        finishHint.setForeground(new Color(100,116,139));
        downloadContent.add(finishHint, BorderLayout.SOUTH);
        download.setContentPane(downloadContent);
        download.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        download.pack();
        download.setLocationRelativeTo(this);
        download.setVisible(true);
        new SwingWorker<ProjectRecord, Void>() {
            @Override
            protected ProjectRecord doInBackground() throws Exception {
                File projectDirectory = svnTemplateProjectService.exportTemplate(parentDirectory, projectName, templateUrl);
                return projectStore.addOrUpdateProject(projectDirectory);
            }

            @Override
            protected void done() {
                download.dispose();
                try {
                    ProjectRecord record = get();
                    refreshProjectList();
                    openProject(record);
                    setStatus("已从数字东安模板创建项目：" + record.getName());
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    JOptionPane.showMessageDialog(MainFrame.this, cause.getMessage(), "创建数字东安模板项目失败",
                            JOptionPane.ERROR_MESSAGE);
                    setStatus("数字东安模板创建失败");
                }
            }
        }.execute();
    }

    private JPanel sidebarCards;private CardLayout sidebarLayout;private AssistantSidebar assistantSidebar;private boolean showingProjectFiles;
    private JPanel buildAssistantSidebar(){
        sidebarLayout=new CardLayout();sidebarCards=new JPanel(sidebarLayout);
        assistantSidebar=new AssistantSidebar(projectStore,()->startConversationIn(null),()->{createProject();refreshAssistantSidebar();},()->LocalKnowledge.open(applicationHost),()->RecentDocuments.open(applicationHost,file->openOfficePreview(file,true)),(project,chat)->activateConversation(project,chat),project->startConversationIn(project),()->{for(MainFrame workspace:conversationWorkspaces.values())if(workspace.currentWorker!=null&&!workspace.currentWorker.isDone()){JOptionPane.showMessageDialog(applicationHost,"任务执行中暂不能删除或重命名，请先结束任务。");return true;}return false;});
        sidebarCards.add(assistantSidebar,"history");sidebarCards.add(buildProjectPanel(),"files");return sidebarCards;
    }
    private void refreshAssistantSidebar(){if(assistantSidebar!=null)assistantSidebar.selected(currentConversation==null?null:currentConversation.getId());}

    private JPanel workspaceBrand() {
        JLabel brandLabel = new JLabel("东曜·灵犀");
        brandLabel.setFont(brandLabel.getFont().deriveFont(1, this.uiFontSize(16)));
        brandLabel.setForeground(TEXT_COLOR);
        JPanel brandPanel = new JPanel(new BorderLayout(0, 1));
        brandPanel.setOpaque(false);
        JLabel brandSubtitle = new JLabel("LINGXI");
        brandSubtitle.setFont(brandSubtitle.getFont().deriveFont(0, this.uiFontSize(10)));
        brandSubtitle.setForeground(new Color(148, 163, 184));
        brandPanel.add((Component)brandLabel, "North");
        brandPanel.add((Component)brandSubtitle, "South");
        JPanel brandGroup = new JPanel(new BorderLayout(UIScale.scale(8), 0));
        brandGroup.setOpaque(false);
        brandGroup.add(new JLabel(brandIcon("dongyao-symbol.png", 34, 28)), BorderLayout.WEST);
        brandGroup.add(brandPanel, BorderLayout.CENTER);
        return brandGroup;
    }

    private JPanel navigationPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(WorkspaceTheme.SIDEBAR);
        panel.setBorder(WorkspaceTheme.sidebarPadding());
        return panel;
    }

    private JScrollPane navigationTree(JTree tree) {
        tree.setRowHeight(UIScale.scale(30));
        tree.setBackground(WorkspaceTheme.SIDEBAR);
        JScrollPane scroll = new JScrollPane(tree);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(WorkspaceTheme.SIDEBAR);
        QuietScrollbars.install(scroll);
        return scroll;
    }

    private JPanel buildProjectPanel() {
        JPanel treeCard = navigationPanel();
        JPanel treeToolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        treeToolbar.setOpaque(false);
        treeToolbar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,0,1,0,BORDER_COLOR),BorderFactory.createEmptyBorder(2,4,6,4)));
        styleIconButton(newFolderButton);
        styleIconButton(newFileButton);
        styleToolbarButton(refreshButton);
        styleToolbarButton(attachmentButton);
        treeToolbar.add(newFolderButton);
        treeToolbar.add(newFileButton);
        treeToolbar.add(refreshButton);JButton projectActions=new JButton("项目…");styleHeaderButton(projectActions);projectActions.addActionListener(e->{JPopupMenu menu=new JPopupMenu();JMenuItem open=new JMenuItem("打开本地项目");open.addActionListener(a->chooseProject());JMenuItem create=new JMenuItem("新建项目");create.addActionListener(a->createProject());JMenuItem knowledge=new JMenuItem("本地知识库");knowledge.addActionListener(a->LocalKnowledge.open(applicationHost));menu.add(open);menu.add(create);menu.add(knowledge);menu.show(projectActions,0,projectActions.getHeight());});treeToolbar.add(projectActions);
        // Message attachments now live in the composer, not the project tree.

        JScrollPane treeScrollPane = navigationTree(fileTree);
        JPanel treeHeader = new JPanel(new BorderLayout());
        treeHeader.setOpaque(false);
        treeHeader.add(createSectionHeader("项目文件", "双击打开 · 勾选作为上下文"), BorderLayout.NORTH);
        treeHeader.add(treeToolbar, BorderLayout.SOUTH);
        treeCard.add(treeHeader, BorderLayout.NORTH);
        treeCard.add(treeScrollPane, BorderLayout.CENTER);
        return treeCard;
    }

    private JButton createIconButton(String tooltip, Icon preferredIcon, Icon fallbackIcon, String fallbackText) {
        Icon icon = preferredIcon == null ? fallbackIcon : preferredIcon;
        JButton button = icon == null ? new JButton(fallbackText) : new JButton(icon);
        button.setToolTipText(tooltip);
        button.setPreferredSize(uiDimension(32, 30));
        button.setMinimumSize(uiDimension(32, 30));
        button.setFocusable(false);
        return button;
    }

    private void styleToolbarButton(JButton button) {
        button.setFocusPainted(false);
        button.setMargin(new Insets(6, 12, 6, 12));
        button.setForeground(TEXT_COLOR);
        button.setBackground(PANEL_BACKGROUND);
        button.setOpaque(true);
        button.putClientProperty("JButton.buttonType", null);
    }

    private void styleHeaderButton(JButton button) {
        button.setFocusPainted(false);
        button.setMargin(new Insets(6, 10, 6, 10));
        button.setForeground(TEXT_COLOR);
        button.setBackground(Color.WHITE);
        button.setBorderPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setOpaque(false);
        button.putClientProperty("JButton.buttonType", null);
    }

    private void styleIconButton(JButton button) {
        button.setFocusPainted(false);
        button.setMargin(new Insets(3, 3, 3, 3));
        button.setBackground(PANEL_SUBTLE_BACKGROUND);
        button.putClientProperty("JButton.buttonType", null);
        button.setPreferredSize(this.uiDimension(32, 30));
        button.setMinimumSize(this.uiDimension(32, 30));
    }

    static void stylePrimaryButton(JButton button) {
        button.setFocusPainted(false);
        button.setMargin(new Insets(7, 15, 7, 15));
        button.setFont(button.getFont().deriveFont(1));
        button.setForeground(Color.WHITE);
        button.setBackground(PRIMARY_COLOR);
        button.setOpaque(false);
        button.putClientProperty("JButton.buttonType", "roundRect");
    }

    static void styleMessageActionButton(JButton button) {
        button.setPreferredSize(uiDimension(78, 36));
        button.setMinimumSize(uiDimension(78, 36));
        button.putClientProperty("JButton.buttonType", "roundRect");
    }

    private float uiFontSize(int baseSize) {
        return (float) UIScale.scale(baseSize);
    }

    static Dimension uiDimension(int width, int height) {
        return new Dimension(UIScale.scale(width), UIScale.scale(height));
    }

    private JPanel createCardPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(PANEL_BACKGROUND);
        panel.setBorder(BorderFactory.createCompoundBorder(new WorkspaceBorder(), BorderFactory.createEmptyBorder(6, 6, 6, 6)));
        return panel;
    }

    private JPanel createSectionHeader(String title, String caption) {
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(titleLabel.getFont().deriveFont(1, this.uiFontSize(14)));
        titleLabel.setForeground(TEXT_COLOR);
        header.add((Component)titleLabel, "West");
        if (caption != null && caption.trim().length() > 0) {
            JLabel captionLabel = new JLabel(caption);
            captionLabel.setForeground(MUTED_TEXT_COLOR);
            captionLabel.setFont(captionLabel.getFont().deriveFont(0, this.uiFontSize(12)));
            captionLabel.setHorizontalAlignment(4);
            captionLabel.setMinimumSize(new Dimension(0, 0));
            captionLabel.setToolTipText(caption);
            header.add((Component)captionLabel, "Center");
        }
        return header;
    }

    private void styleSplitPane(JSplitPane splitPane) {
        splitPane.setBorder(BorderFactory.createEmptyBorder());
        splitPane.setDividerSize(UIScale.scale(6));
        splitPane.setContinuousLayout(true);
        splitPane.setBackground(APP_BACKGROUND);
    }

    private JPanel buildRightPanel() {
        JPanel rightPanel = new JPanel(new BorderLayout(8, 8));
        rightPanel.setBackground(APP_BACKGROUND);
        rightPanel.setBorder(BorderFactory.createEmptyBorder(12, 4, 12, 10));
        this.conversationArea = this.createConversationTimelineArea();
        DesktopMascot.connectSelection(this.conversationArea, () -> this.requirementArea, () -> config);
        this.conversationArea.setEditable(false);
        this.conversationArea.setBackground(PANEL_BACKGROUND);
        this.conversationArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        this.requirementArea = new ConversationInputArea(3, 60);
        DesktopMascot.connectSelection(this.requirementArea, () -> this.requirementArea, () -> config);
        this.requirementArea.setLineWrap(true);
        this.requirementArea.setWrapStyleWord(true);
        this.requirementArea.setBackground(Color.WHITE);
        this.requirementArea.putClientProperty("JTextField.placeholderText", "在此输入代码修改需求或对话内容（Enter发送，Shift+Enter换行）...");
        TextEditingActions.install(this.requirementArea);
        this.requirementArea.setTransferHandler(this.codingAttachments.handler(this.requirementArea.getTransferHandler()));
        this.installMessageInputActions();
        JPanel inputPanel = this.createCardPanel();
        this.styleConversationInputPanel(inputPanel);
        this.sendButton = new JButton("发送");
        this.stylePrimaryButton(this.sendButton);
        this.styleMessageActionButton(this.sendButton);
        this.sendButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.generateChanges();
            }
        });
        this.messageAttachmentButton = new JButton("+");
        this.messageAttachmentButton.setToolTipText("添加本次附件 · 支持 Ctrl+V 粘贴截图或文件");
        this.messageAttachmentButton.setEnabled(false);
        this.styleToolbarButton(this.messageAttachmentButton);
        this.styleMessageActionButton(this.messageAttachmentButton);
        this.messageAttachmentButton.addActionListener(e -> this.codingAttachments.chooseFiles());
        JPanel sendButtonWrapper = composerActions();
        sendButtonWrapper.setOpaque(false);
        sendButtonWrapper.add(this.messageAttachmentButton);
        sendButtonWrapper.add(createContextButton(false));
        addModelSelector(sendButtonWrapper);
        sendButtonWrapper.add(this.sendButton);

        inputPanel.add((Component)this.composerHeading(this.codingAttachments), "North");
        JScrollPane requirementScrollPane = new JScrollPane(this.requirementArea);
        requirementScrollPane.setTransferHandler(this.codingAttachments.handler(null));
        inputPanel.setTransferHandler(this.codingAttachments.handler(null));
        sendButtonWrapper.setTransferHandler(this.codingAttachments.handler(null));
        requirementScrollPane.setBorder(BorderFactory.createEmptyBorder());
        inputPanel.add((Component)requirementScrollPane, "Center");
        inputPanel.add((Component)this.composerFooter(sendButtonWrapper, false), "South");
        this.conversationPanel = new JPanel(new BorderLayout());
        this.conversationPanel.setOpaque(false);
        this.conversationPanel.setMinimumSize(this.uiDimension(0, 270));
        this.conversationPanel.setLayout(new BorderLayout(0, 8));
        this.conversationPanel.add((Component)this.resizableComposer(this.wrapRichArea("对话", this.conversationArea), inputPanel, false), "Center");
        this.changeComboBox = new JComboBox();
        this.changeComboBox.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.showSelectedChange();
            }
        });
        JPanel previewHeader = new JPanel(new BorderLayout(6, 4));
        previewHeader.setBackground(PANEL_BACKGROUND);
        previewHeader.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        this.editorFileLabel = new JLabel("未选择文件");
        this.editorFileLabel.setForeground(new Color(31, 41, 55));
        this.editorFileLabel.setPreferredSize(this.uiDimension(210, 30));
        JPanel previewActions = new JPanel(new FlowLayout(2, 6, 0));
        previewActions.setOpaque(false);
        this.saveFileButton = new JButton("保存文件");
        this.saveFileButton.setEnabled(false);
        this.styleToolbarButton(this.saveFileButton);
        this.saveFileButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.saveCurrentFile();
            }
        });
        this.applyInlineButton = new JButton("应用当前");
        this.applyInlineButton.setEnabled(false);
        this.stylePrimaryButton(this.applyInlineButton);
        this.applyInlineButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.applyCurrentChange();
            }
        });
        this.applyAllInlineButton = new JButton("应用全部");
        this.applyAllInlineButton.setEnabled(false);
        this.styleToolbarButton(this.applyAllInlineButton);
        this.applyAllInlineButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.applyChanges();
            }
        });
        this.discardInlineButton = new JButton("放弃修改");
        this.discardInlineButton.setEnabled(false);
        this.styleToolbarButton(this.discardInlineButton);
        this.discardInlineButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.discardCurrentResponse();
            }
        });
        previewActions.add(this.saveFileButton);
        previewActions.add(this.applyInlineButton);
        previewActions.add(this.applyAllInlineButton);
        previewActions.add(this.discardInlineButton);
        JPanel changeSelector = new JPanel(new BorderLayout(4, 0));
        changeSelector.setOpaque(false);
        changeSelector.add((Component)new JLabel("AI 修改文件："), "West");
        changeSelector.add(this.changeComboBox, "Center");
        previewHeader.add((Component)this.editorFileLabel, "North");
        previewHeader.add((Component)changeSelector, "Center");
        previewHeader.add((Component)previewActions, "East");
        this.originalArea = this.createFoldableCodePane(true);
        TextEditingActions.install(this.originalArea);
        this.editorPreviewPanel = this.createCardPanel();
        this.editorPreviewPanel.setMinimumSize(new Dimension(0, 0));
        JPanel editorHeader = new JPanel(new BorderLayout());
        editorHeader.setOpaque(false);
        editorHeader.add((Component)this.createSectionHeader("代码编辑与修改预览", "点击行号左侧的三角可折叠代码块"), "North");
        editorHeader.add((Component)previewHeader, "South");
        this.editorPreviewPanel.add((Component)editorHeader, "North");
        JPanel codeContent = this.wrapFoldableCodeArea(null, this.originalArea);
        codeContent.setBorder(BorderFactory.createEmptyBorder());
        this.editorPreviewPanel.add((Component)codeContent, "Center");
        this.workspaceVerticalSplitPane = new WorkspaceSplitPane(this.editorPreviewPanel, this.conversationPanel);
        this.styleSplitPane(this.workspaceVerticalSplitPane);
        this.editorPreviewPanel.setVisible(false);
        this.workspaceVerticalSplitPane.setDividerSize(0);
        rightPanel.add((Component)this.workspaceVerticalSplitPane, "Center");
        return rightPanel;
    }

    private JPanel buildDatabaseWorkspacePanel(int workspaceBottomHeight) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(APP_BACKGROUND);
        panel.setBorder(BorderFactory.createEmptyBorder());
        JPanel header = new JPanel(new BorderLayout(16, 8));
        header.setBackground(HEADER_BACKGROUND);
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR), BorderFactory.createEmptyBorder(10, 18, 10, 18)));
        header.add(workspaceBrand(), BorderLayout.WEST);
        JPanel headerActions = new JPanel(new FlowLayout(0, 6, 0));
        headerActions.setOpaque(false);
        JButton codeModeButton = new JButton("智码模式");
        this.styleHeaderButton(codeModeButton);
        codeModeButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.returnFromDatabaseWorkspace();
            }
        });
        JButton databaseModeButton = new JButton("数据库模式");
        this.stylePrimaryButton(databaseModeButton);
        this.databaseConnectionLabel = new JLabel();
        this.databaseConnectionLabel.setForeground(new Color(75, 85, 99));
        JButton databaseSettingsButton = new JButton("数据库连接设置");
        this.styleHeaderButton(databaseSettingsButton);
        databaseSettingsButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.openDatabaseSettings();
            }
        });
        JButton clearButton = new JButton("清空查询历史");
        this.styleHeaderButton(clearButton);
        clearButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.clearDatabaseConversation();
            }
        });
        JButton logButton = new JButton("错误日志");
        this.styleHeaderButton(logButton);
        logButton.setToolTipText(this.errorLogger.getLogFile().getAbsolutePath());
        logButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.openErrorLogFolder();
            }
        });
        this.databaseArtifactButton = new JButton("保存到...");
        this.styleHeaderButton(this.databaseArtifactButton);
        this.databaseArtifactButton.setVisible(false);
        this.databaseArtifactButton.addPropertyChangeListener("enabled", event ->
                databaseArtifactButton.setVisible(databaseArtifactButton.isEnabled()));
        this.databaseArtifactButton.setEnabled(false);
        this.databaseArtifactButton.setToolTipText("选择位置保存最新生成的数据库文件");
        this.databaseArtifactButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.exportLatestDatabaseArtifact();
            }
        });
        this.databaseConversationListButton = new JButton("对话列表");
        this.styleHeaderButton(this.databaseConversationListButton);
        this.databaseConversationListButton.setToolTipText("切换、新建或删除数据库对话");
        this.databaseConversationListButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.showDatabaseConversationMenu();
            }
        });
        headerActions.add(this.databaseConversationListButton);
        headerActions.add(databaseSettingsButton);
        headerActions.add(clearButton);
        headerActions.add(this.databaseArtifactButton);
        headerActions.add(logButton);
        JPanel modeAnchorPanel = new JPanel(new FlowLayout(2, 6, 0));
        modeAnchorPanel.setOpaque(false);
        if (codeModeButton.getActionListeners().length == 0) {
            codeModeButton.addActionListener(e -> this.switchAssistantMode("coding"));
        }
        modeAnchorPanel.add(modeMenu(officeModeButton(), codeModeButton, databaseModeButton));
        modeAnchorPanel.add(this.createAccountButton());
        header.add((Component)headerActions, "Center");
        header.add((Component)modeAnchorPanel, "East");
        this.databaseConversationArea = this.createConversationTimelineArea();
        DesktopMascot.connectSelection(this.databaseConversationArea, () -> this.databaseRequirementArea, () -> config);
        this.databaseConversationArea.setEditable(false);
        this.databaseConversationArea.setBackground(PANEL_BACKGROUND);
        this.databaseConversationArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        this.databaseSqlPreviewArea = this.createCodePane(false);
        this.databaseSqlPreviewArea.setText("数据库 Agent 生成的 SQL 会显示在这里。写入 SQL 必须确认后才会执行。");
        this.installDatabaseSqlCopyActions();
        this.databaseResultPreviewArea = new JTextPane();
        this.databaseResultPreviewArea.setEditable(false);
        this.databaseResultPreviewArea.setBackground(PANEL_SUBTLE_BACKGROUND);
        this.databaseResultPreviewArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        this.databaseResultPreviewArea.setText("查询结果、表结构或生成文件信息会显示在这里。");
        JPanel databasePreviewSplit = this.buildDatabaseResultPreviewPanel();
        JPanel resultSplit = this.wrapRichArea("对话", this.databaseConversationArea);
        this.databaseRequirementArea = new ConversationInputArea(3, 80);
        DesktopMascot.connectSelection(this.databaseRequirementArea, () -> this.databaseRequirementArea, () -> config);
        this.databaseRequirementArea.setLineWrap(true);
        this.databaseRequirementArea.setWrapStyleWord(true);
        this.databaseRequirementArea.setBackground(Color.WHITE);
        TextEditingActions.install(this.databaseRequirementArea);
        this.databaseRequirementArea.setTransferHandler(this.databaseAttachments.handler(this.databaseRequirementArea.getTransferHandler()));
        this.databaseRequirementArea.putClientProperty("JTextField.placeholderText", "例如：查询张三的年假；新增一条员工记录；把张三年假更新为 10 天；删除某条记录。写入前会展示 SQL 并要求确认。");
        this.installDatabaseMessageInputActions();
        JPanel inputPanel = this.createCardPanel();
        this.styleConversationInputPanel(inputPanel);
        this.databaseSendButton = new JButton("发送");
        this.styleMessageActionButton(this.databaseSendButton);
        this.stylePrimaryButton(this.databaseSendButton);
        this.databaseSendButton.addActionListener(new ActionListener(){

            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.sendDatabaseQuery();
            }
        });
        inputPanel.add((Component)this.composerHeading(this.databaseAttachments), "North");
        inputPanel.setMinimumSize(this.uiDimension(0, 155));
        inputPanel.setTransferHandler(this.databaseAttachments.handler(null));
        JScrollPane databaseRequirementScrollPane = new JScrollPane(this.databaseRequirementArea);
        databaseRequirementScrollPane.setBorder(BorderFactory.createEmptyBorder());
        inputPanel.add((Component)databaseRequirementScrollPane, "Center");
        JPanel databaseSendWrapper = composerActions();
        databaseSendWrapper.setOpaque(false);
        databaseSendWrapper.setBorder(BorderFactory.createEmptyBorder(0, 8, UIScale.scale(3), 4));
        JButton addDatabaseAttachment = new JButton("+");
        this.styleToolbarButton(addDatabaseAttachment);
        this.styleMessageActionButton(addDatabaseAttachment);
        addDatabaseAttachment.setToolTipText("添加本次附件 · 支持 Ctrl+V 粘贴");
        addDatabaseAttachment.addActionListener(e -> this.databaseAttachments.chooseFiles());
        databaseSendWrapper.add(addDatabaseAttachment);
        databaseSendWrapper.add(createContextButton(true));
        addModelSelector(databaseSendWrapper);
        databaseSendWrapper.add(this.databaseSendButton);

        inputPanel.add((Component)this.composerFooter(databaseSendWrapper, true), "South");
        JPanel conversationAndInput = new JPanel(new BorderLayout(0, 8));
        conversationAndInput.setOpaque(false);
        conversationAndInput.setMinimumSize(this.uiDimension(0, 270));
        conversationAndInput.add((Component)this.resizableComposer(resultSplit, inputPanel, true), "Center");
        WorkspaceSplitPane rightVertical = new WorkspaceSplitPane(databasePreviewSplit, conversationAndInput);
        this.styleSplitPane(rightVertical);
        databasePreviewPane = rightVertical;
        setDatabasePreviewVisible(false);
        JPanel databaseObjectPanel = this.buildDatabaseObjectPanel();
        JSplitPane mainSplit = new JSplitPane(1, databaseObjectPanel, rightVertical);
        mainSplit.setDividerLocation(UIScale.scale(276));
        mainSplit.setResizeWeight(0.0);
        this.styleSplitPane(mainSplit);
        JPanel rightContent = new JPanel(new BorderLayout());
        rightContent.setOpaque(false);
        rightContent.setBorder(BorderFactory.createEmptyBorder(12, 4, 12, 10));
        rightContent.add(rightVertical);
        mainSplit.setRightComponent(rightContent);
        panel.add((Component)header, "North");
        panel.add((Component)mainSplit, "Center");
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(PANEL_BACKGROUND);
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COLOR), BorderFactory.createEmptyBorder(6, 12, 7, 12)));
        JLabel safetyHint = new JLabel("数据库工作台 · 写入操作需确认");
        safetyHint.setForeground(MUTED_TEXT_COLOR);
        footer.add((Component)safetyHint, "West");
        footer.add((Component)this.databaseConnectionLabel, "East");
        JPanel bottom = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                if (databaseConversationMessages.isEmpty() && !databasePreviewPane.getTopComponent().isVisible()) {
                    size.height = Math.max(size.height, workspaceBottomHeight);
                }
                return size;
            }
        };
        bottom.setOpaque(false);
        bottom.add(footer, BorderLayout.SOUTH);
        panel.add(bottom, BorderLayout.SOUTH);
        this.refreshModeButtons(this.cardPanel);
        this.updateDatabaseConnectionLabel();
        this.updateDatabaseConversationArea();
        return panel;
    }

    private JPanel buildDatabaseObjectPanel() {
        JPanel panel = navigationPanel();
        panel.setMinimumSize(uiDimension(220, 0));
        JPanel toolbar = new JPanel(new BorderLayout(6, 6));
        toolbar.setOpaque(false);
        toolbar.add(createSectionHeader("数据库对象", "本地索引，不占用模型上下文"), BorderLayout.NORTH);
        databaseObjectSearchField = new JTextField();
        databaseObjectSearchField.putClientProperty("JTextField.placeholderText", "搜索表名或业务词");
        JPanel searchRow = new JPanel(new BorderLayout(5, 0));
        searchRow.setOpaque(false);
        searchRow.add(databaseObjectSearchField, BorderLayout.CENTER);
        JButton searchButton = new JButton("搜索");
        JButton refreshButton = new JButton("刷新");
        styleToolbarButton(searchButton);
        styleToolbarButton(refreshButton);
        JPanel searchActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        searchActions.setOpaque(false);
        searchActions.add(searchButton);
        searchActions.add(refreshButton);
        searchRow.add(searchActions, BorderLayout.EAST);
        toolbar.add(searchRow, BorderLayout.SOUTH);

        databaseObjectTreeModel = new DefaultTreeModel(new DefaultMutableTreeNode("请刷新数据库对象"));
        databaseObjectTree = new JTree(databaseObjectTreeModel);
        databaseObjectTree.setRootVisible(true);
        databaseObjectTree.setShowsRootHandles(true);
        databaseObjectTree.addTreeSelectionListener(e -> {
            Object node = databaseObjectTree.getLastSelectedPathComponent();
            if (node instanceof DefaultMutableTreeNode) {
                Object value = ((DefaultMutableTreeNode) node).getUserObject();
                if (value instanceof DatabaseObjectItem && "table".equals(((DatabaseObjectItem) value).kind)) openSelectedDatabaseObject();
            }
        });
        databaseObjectTree.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() >= 2 && databaseObjectTree.getLastSelectedPathComponent() instanceof DefaultMutableTreeNode
                        && ((DefaultMutableTreeNode) databaseObjectTree.getLastSelectedPathComponent()).getUserObject() instanceof DatabaseObjectItem
                        && "artifact".equals(((DatabaseObjectItem) ((DefaultMutableTreeNode) databaseObjectTree.getLastSelectedPathComponent()).getUserObject()).kind)) {
                    openSelectedDatabaseObject();
                }
            }
        });
        ActionListener refreshAction = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                refreshDatabaseObjectTree(databaseObjectSearchField.getText());
            }
        };
        searchButton.addActionListener(refreshAction);
        databaseObjectSearchField.addActionListener(refreshAction);
        refreshButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                databaseObjectSearchField.setText("");
                refreshDatabaseObjectTree("");
            }
        });
        panel.add(toolbar, BorderLayout.NORTH);
        panel.add(navigationTree(databaseObjectTree), BorderLayout.CENTER);
        return panel;
    }

    private void refreshDatabaseObjectTree(final String filter) {
        if (databaseObjectTreeModel == null) {
            return;
        }
        if (config.getDatabaseJdbcUrl().trim().isEmpty()) {
            databaseObjectCatalog = null;
            databaseObjectTreeModel.setRoot(new DefaultMutableTreeNode("请先在上方设置数据库连接"));
            return;
        }
        databaseObjectTreeModel.setRoot(new DefaultMutableTreeNode("正在读取数据库对象…"));
        new SwingWorker<DatabaseCatalog, Void>() {
            @Override
            protected DatabaseCatalog doInBackground() throws Exception {
                return new DatabaseQueryService(config).readCatalog();
            }

            @Override
            protected void done() {
                try {
                    databaseObjectCatalog = get();
                    populateDatabaseObjectTree(databaseObjectCatalog, filter);
                } catch (Exception ex) {
                    Throwable cause = unwrap(ex);
                    errorLogger.log("读取数据库对象失败", cause);
                    databaseObjectTreeModel.setRoot(new DefaultMutableTreeNode(
                            "读取失败：" + oneLine(cause.getMessage(), 80)));
                }
            }
        }.execute();
    }

    private void populateDatabaseObjectTree(DatabaseCatalog catalog, String filter) {
        String schema = catalog.getSchemaName() == null || catalog.getSchemaName().trim().length() == 0
                ? "当前连接" : catalog.getSchemaName();
        DefaultMutableTreeNode root = new DefaultMutableTreeNode(schema);
        List<String> names = filter == null || filter.trim().length() == 0
                ? catalog.getTableNames() : catalog.searchTableNames(filter, 5000);
        DefaultMutableTreeNode tables = new DefaultMutableTreeNode("表和视图 (" + names.size() + ")");
        for (String name : names) {
            tables.add(new DefaultMutableTreeNode(new DatabaseObjectItem("table", name, null)));
        }
        root.add(tables);
        DefaultMutableTreeNode files = new DefaultMutableTreeNode("生成文件 (" + databaseArtifacts.size() + ")");
        for (File artifact : databaseArtifacts) {
            files.add(new DefaultMutableTreeNode(new DatabaseObjectItem("artifact", artifact.getName(), artifact)));
        }
        root.add(files);
        databaseObjectTreeModel.setRoot(root);
        databaseObjectTree.expandRow(0);
        databaseObjectTree.expandRow(1);
    }

    private void openSelectedDatabaseObject() {
        TreePath selection = databaseObjectTree == null ? null : databaseObjectTree.getSelectionPath();
        if (selection == null) {
            return;
        }
        Object component = selection.getLastPathComponent();
        Object value = component instanceof DefaultMutableTreeNode
                ? ((DefaultMutableTreeNode) component).getUserObject() : null;
        if (!(value instanceof DatabaseObjectItem)) {
            return;
        }
        final DatabaseObjectItem item = (DatabaseObjectItem) value;
        if ("artifact".equals(item.kind) && item.file != null) {
            try {
                Desktop.getDesktop().open(item.file);
            } catch (Exception ex) {
                showError("打开生成文件失败", ex);
            }
            return;
        }
        if (!"table".equals(item.kind) || databaseObjectCatalog == null) {
            return;
        }
        setDatabasePreviewVisible(true);
        databaseTablePreview.load(config, databaseObjectCatalog, item.name);
    }

    private void resetDatabasePreview() {
        databaseObjectTree.clearSelection();
        setDatabasePreviewVisible(false);
    }

    private void setDatabasePreviewVisible(boolean visible) {
        Component preview = databasePreviewPane.getTopComponent();
        if (preview.isVisible() == visible) {
            return;
        }
        preview.setVisible(visible);
        databasePreviewPane.setDividerSize(visible ? UIScale.scale(6) : 0);
        if (visible) {
            databasePreviewPane.setDividerLocation(0.36d);
        }
        databasePreviewPane.revalidate();
        databasePreviewPane.repaint();
    }

    private void updateDatabasePreviewAreas() {
        if (databaseSqlPreviewArea != null) {
            databaseSqlPreviewArea.setText(databaseLastSql == null || databaseLastSql.trim().length() == 0
                    ? "本轮没有生成 SQL。" : databaseLastSql.trim());
            databaseSqlPreviewArea.setCaretPosition(0);
        }
        if (databaseResultPreviewArea != null) {
            StringBuilder value = new StringBuilder();
            if (databaseLastRawResult != null && databaseLastRawResult.trim().length() > 0) {
                value.append(databaseLastRawResult.trim());
            }
            if (!databaseArtifacts.isEmpty()) {
                if (value.length() > 0) {
                    value.append("\n\n");
                }
                value.append("已准备生成文件（尚未保存到你的指定目录）：");
                for (File artifact : databaseArtifacts) {
                    value.append("\n• ").append(artifact.getName());
                }
            }
            databaseResultPreviewArea.setText(value.length() == 0 ? "本轮没有数据结果。" : value.toString());
            databaseResultPreviewArea.setCaretPosition(0);
            if (databaseTablePreview != null) databaseTablePreview.showResults();
            if (value.length() > 0) setDatabasePreviewVisible(true);
        }
        if (databaseArtifactButton != null) {
            databaseArtifactButton.setEnabled(!databaseArtifacts.isEmpty());
        }
        refreshDatabaseArtifactActions();
        if (databaseObjectCatalog != null) {
            populateDatabaseObjectTree(databaseObjectCatalog,
                    databaseObjectSearchField == null ? "" : databaseObjectSearchField.getText());
        }
    }

    private void exportLatestDatabaseArtifact() {
        if (databaseArtifacts.isEmpty()) {
            JOptionPane.showMessageDialog(applicationHost, "当前没有可导出的数据库文件。");
            return;
        }
        File source = databaseArtifacts.get(databaseArtifacts.size() - 1);
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("导出数据库生成文件");
        chooser.setSelectedFile(new File(source.getName()));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            if (chooser.getSelectedFile().isFile()) {
                int overwrite = JOptionPane.showConfirmDialog(applicationHost,
                        "目标文件已存在，是否覆盖？\n" + chooser.getSelectedFile().getAbsolutePath(),
                        "确认覆盖", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (overwrite != JOptionPane.YES_OPTION) {
                    return;
                }
            }
            Files.copy(source.toPath(), chooser.getSelectedFile().toPath(), StandardCopyOption.REPLACE_EXISTING);
            com.company.aicoding.account.UsageTracker.record("database_export");
            setStatus("已保存文件：" + chooser.getSelectedFile().getAbsolutePath());
        } catch (Exception ex) {
            showError("导出数据库文件失败", ex);
        }
    }

    private void refreshDatabaseArtifactActions() {
        if (databaseArtifactActionsPanel == null) {
            return;
        }
        databaseArtifactActionsPanel.removeAll();
        if (!databaseArtifacts.isEmpty()) {
            final File artifact = databaseArtifacts.get(databaseArtifacts.size() - 1);
            JLabel label = new JLabel("文件：" + artifact.getName());
            label.setForeground(MUTED_TEXT_COLOR);
            databaseArtifactActionsPanel.add(label);
            JButton open = new JButton("打开");
            styleLinkButton(open);
            open.setToolTipText(artifact.getAbsolutePath());
            open.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    openDatabaseArtifact(artifact);
                }
            });
            installDatabaseArtifactPopup(open, artifact);
            JButton locate = new JButton("打开所在目录");
            styleLinkButton(locate);
            locate.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    openDatabaseArtifactDirectory(artifact);
                }
            });
            installDatabaseArtifactPopup(locate, artifact);
            JButton save = new JButton("保存到...");
            styleLinkButton(save);
            save.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    exportLatestDatabaseArtifact();
                }
            });
            installDatabaseArtifactPopup(save, artifact);
            databaseArtifactActionsPanel.add(open);
            databaseArtifactActionsPanel.add(locate);
            databaseArtifactActionsPanel.add(save);
        }
        databaseArtifactActionsPanel.revalidate();
        databaseArtifactActionsPanel.repaint();
    }

    private void installDatabaseArtifactPopup(final JComponent component, final File artifact) {
        component.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                showDatabaseArtifactPopupIfNeeded(e, artifact);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                showDatabaseArtifactPopupIfNeeded(e, artifact);
            }
        });
    }

    private void showDatabaseArtifactPopupIfNeeded(MouseEvent event, final File artifact) {
        if (!event.isPopupTrigger()) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        JMenuItem open = new JMenuItem("打开文件");
        open.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openDatabaseArtifact(artifact);
            }
        });
        JMenuItem locate = new JMenuItem("打开所在目录");
        locate.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openDatabaseArtifactDirectory(artifact);
            }
        });
        JMenuItem save = new JMenuItem("保存到指定位置...");
        save.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                exportLatestDatabaseArtifact();
            }
        });
        menu.add(open);
        menu.add(locate);
        menu.add(save);
        menu.show(event.getComponent(), event.getX(), event.getY());
    }

    private void openDatabaseArtifact(File artifact) {
        try {
            if (artifact == null || !artifact.isFile()) {
                throw new IOException("生成文件已不存在。");
            }
            Desktop.getDesktop().open(artifact);
        } catch (Exception ex) {
            showError("打开生成文件失败", ex);
        }
    }

    private void openDatabaseArtifactDirectory(File artifact) {
        try {
            File parent = artifact == null ? null : artifact.getParentFile();
            if (parent == null || !parent.isDirectory()) {
                throw new IOException("生成文件所在目录已不存在。");
            }
            Desktop.getDesktop().open(parent);
        } catch (Exception ex) {
            showError("打开生成文件所在目录失败", ex);
        }
    }

    private static final class DatabaseObjectItem {
        private final String kind;
        private final String name;
        private final File file;

        private DatabaseObjectItem(String kind, String name, File file) {
            this.kind = kind;
            this.name = name;
            this.file = file;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private JTextPane createCodePane(boolean editable) {
        JTextPane area = new JTextPane();
        area.setEditable(editable);
        area.setContentType("text/plain");
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, UIScale.scale(13)));
        area.setBackground(editable ? PANEL_BACKGROUND : PANEL_SUBTLE_BACKGROUND);
        area.setMargin(new Insets(10, 10, 10, 10));
        return area;
    }

    private FoldableCodePane createFoldableCodePane(boolean editable) {
        FoldableCodePane area = new FoldableCodePane();
        area.setEditable(editable);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, UIScale.scale(13)));
        area.setBackground(editable ? PANEL_BACKGROUND : PANEL_SUBTLE_BACKGROUND);
        area.setMargin(new Insets(10, 10, 10, 10));
        return area;
    }

    private JPanel wrapArea(String title, JTextPane area) {
        JScrollPane scrollPane = new JScrollPane(area);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        JPanel panel = createCardPanel();
        panel.setPreferredSize(uiDimension(400, 360));
        panel.add(createSectionHeader(title, null), BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private JPanel wrapFoldableCodeArea(String title, FoldableCodePane area) {
        JScrollPane scrollPane = area.createScrollPane();
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        JPanel panel = createCardPanel();
        panel.setPreferredSize(uiDimension(400, 360));
        if (title != null) panel.add(createSectionHeader(title, "点击行号左侧的三角可折叠代码块"), BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private JPanel wrapPlainArea(String title, JTextArea area) {
        JScrollPane scrollPane = new JScrollPane(area);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        JPanel panel = createCardPanel();
        panel.setPreferredSize(uiDimension(260, 120));
        panel.add(createSectionHeader(title, null), BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private JPanel wrapRichArea(String title, JTextPane area) {
        JScrollPane scrollPane = new JScrollPane(area);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        JPanel panel = createCardPanel();
        panel.setPreferredSize(uiDimension(420, 140));
        JPanel richHeader=createSectionHeader(title,null);
        if(area instanceof ConversationTextPane){
            JButton latest=new JButton("↓ 返回最新");styleLinkButton(latest);richHeader.add(latest,BorderLayout.EAST);
            ((ConversationTextPane)area).attachScroll(scrollPane,latest);
        }
        panel.add(richHeader, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private JTextPane createConversationTimelineArea() {
        ConversationTextPane pane = new ConversationTextPane();
        pane.setToolTipText("Ctrl + 滚轮：仅缩放此对话区（70%—200%）");
        pane.addMouseWheelListener(event -> {
            if (!event.isControlDown()) {
                JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, pane);
                if (scroll != null) scroll.dispatchEvent(SwingUtilities.convertMouseEvent(pane, event, scroll));
                return;
            }
            event.consume();
            javax.swing.JViewport viewport = (javax.swing.JViewport) SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, pane);
            final int oldY = viewport == null ? 0 : viewport.getViewPosition().y;
            double previous = pane.zoom;
            pane.zoom = Math.max(.7, Math.min(2, Math.round((pane.zoom-event.getPreciseWheelRotation()*.1)*100)/100.0));
            if (previous == pane.zoom) return;
            if (pane == databaseConversationArea) updateDatabaseConversationArea(); else updateConversationArea();
            if (viewport != null) SwingUtilities.invokeLater(() -> viewport.setViewPosition(new java.awt.Point(0,
                    Math.max(0, Math.min((int)(oldY*pane.zoom/previous), pane.getHeight()-viewport.getHeight())))));
        });
        return pane;
    }

    private JPanel buildDatabaseSqlPreviewPanel() {
        JScrollPane scrollPane = new JScrollPane(databaseSqlPreviewArea);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        JPanel panel = createCardPanel();
        panel.setPreferredSize(uiDimension(420, 140));
        JPanel header = createSectionHeader("SQL 预览", null);
        JButton copyButton = new JButton("复制 SQL");
        styleLinkButton(copyButton);
        copyButton.setToolTipText("复制当前 SQL 到剪贴板");
        copyButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copyDatabaseSqlPreview();
            }
        });
        header.add(copyButton, BorderLayout.EAST);
        panel.add(header, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private void installDatabaseSqlCopyActions() {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem copy = new JMenuItem("复制 SQL");
        copy.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copyDatabaseSqlPreview();
            }
        });
        menu.add(copy);
        databaseSqlPreviewArea.setComponentPopupMenu(menu);
        InputMap inputMap = databaseSqlPreviewArea.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actionMap = databaseSqlPreviewArea.getActionMap();
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_C, InputEvent.CTRL_DOWN_MASK),
                "copy-current-database-sql");
        actionMap.put("copy-current-database-sql", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copyDatabaseSqlPreview();
            }
        });
    }

    private void copyDatabaseSqlPreview() {
        String sql = databaseLastSql == null ? "" : databaseLastSql.trim();
        if (sql.length() == 0) {
            setStatus("当前没有可复制的 SQL");
            return;
        }
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sql), null);
            setStatus("SQL 已复制到剪贴板");
        } catch (Exception ex) {
            showError("复制 SQL 失败", ex);
        }
    }

    private JPanel buildDatabaseResultPreviewPanel() {
        JPanel panel = createCardPanel();
        panel.setPreferredSize(uiDimension(420, 140));
        panel.add(createSectionHeader("结果与数据预览", "查询结果不会自动完整发送给模型"), BorderLayout.NORTH);
        databaseTablePreview = new DatabaseTablePreview(databaseResultPreviewArea);
        panel.add(databaseTablePreview, BorderLayout.CENTER);
        databaseArtifactActionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
        databaseArtifactActionsPanel.setOpaque(false);
        databaseArtifactActionsPanel.setBorder(BorderFactory.createEmptyBorder(4, 7, 4, 7));
        panel.add(databaseArtifactActionsPanel, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel composerHeading(MessageAttachmentTray attachments) {
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        heading.add(attachments, BorderLayout.CENTER);
        return heading;
    }

    private JPanel composerActions() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        return actions;
    }

    private JPanel composerFooter(JPanel actions, boolean database) {
        final JButton[] attachmentAction={null};for(Component component:actions.getComponents())if(component instanceof JButton&&"+".equals(((JButton)component).getText())){attachmentAction[0]=(JButton)component;actions.remove(component);}

        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);
        JLabel hint = new JLabel(database ? "Enter 发送 · 写入前确认" : "Enter 发送 · Shift+Enter 换行");
        hint.setForeground(MUTED_TEXT_COLOR);
        hint.setFont(hint.getFont().deriveFont(uiFontSize(11)));
        hint.setToolTipText("Ctrl+V 粘贴截图 / 文件 · 拖入文件添加本次附件");
        JPanel options = new JPanel(new WrapFlowLayout());
        options.setOpaque(false);
        JCheckBox thinking = new JCheckBox("思考", config.isThinkingEnabled());
        thinking.setOpaque(false);
        thinking.setToolTipText("控制后续发送的请求；已发送请求使用发送时的状态。参数格式在设置中选择。");
        if (database) databaseThinkingBox = thinking; else codingThinkingBox = thinking;
        thinking.addActionListener(e -> {
            config = config.withThinking(thinking.isSelected(), config.getThinkingParameterFormat(), config.getThinkingCustomTemplate());
            syncThinkingCheckboxes();
            try { config.save(); } catch (IOException ex) { setStatus("思考开关已生效，但保存设置失败：" + ex.getMessage()); }
        });
        JButton optionButton=new JButton("+");styleLinkButton(optionButton);optionButton.setToolTipText("思考、权限、模板与扩展");
        optionButton.setToolTipText("更多功能");optionButton.addActionListener(e->{JPopupMenu menu=buildComposerOptionsMenu(database);if(attachmentAction[0]!=null){JMenuItem attach=new JMenuItem("添加附件…");attach.setEnabled(attachmentAction[0].isEnabled());attach.addActionListener(a->attachmentAction[0].doClick());menu.insert(attach,0);}for(int i=menu.getComponentCount()-1;i>=0;i--){Component item=menu.getComponent(i);if(item instanceof JMenu&&Arrays.asList("知识库启用","模型思考","操作权限").contains(((JMenu)item).getText()))menu.remove(i);}menu.show(optionButton,0,-menu.getPreferredSize().height);});options.add(optionButton);
        for(String[] entry:new String[][]{{"权限","操作权限"},{"思考","模型思考"},{"知识库","知识库启用"}}){if(database&&entry[0].equals("知识库"))continue;JButton quick=new JButton(entry[0]);styleLinkButton(quick);quick.addActionListener(e->{JPopupMenu source=buildComposerOptionsMenu(database);for(Component component:source.getComponents())if(component instanceof JMenu&&entry[1].equals(((JMenu)component).getText())){JMenu submenu=(JMenu)component;JPopupMenu popup=new JPopupMenu();for(Component item:submenu.getMenuComponents())popup.add(item);popup.show(quick,0,-popup.getPreferredSize().height);break;}});options.add(quick);}
        hint.setVisible(false);
        footer.add(options, BorderLayout.CENTER);
        footer.add(actions, BorderLayout.EAST);
        return footer;
    }

    public static void captureScreenshot() {
        final MainFrame target=visibleWorkspace==null?applicationHost:visibleWorkspace;
        if(target==null)return;
        final boolean database="database".equals(target.activeCard);
        ScreenshotEditor.capture(image->{
            MessageAttachmentTray tray=database?target.databaseAttachments:target.codingAttachments;
            boolean added=tray!=null&&tray.addImage(image);
            target.setStatus(added?"截图已加入附件，也已复制到剪贴板":"截图已复制到剪贴板，可稍后粘贴");
            if(applicationHost!=null){applicationHost.setVisible(true);applicationHost.setExtendedState(JFrame.NORMAL);applicationHost.toFront();}
            JTextArea input=database?target.databaseRequirementArea:target.requirementArea;
            if(input!=null)input.requestFocusInWindow();
        });
    }

    private JPopupMenu buildComposerOptionsMenu(boolean database){
        JPopupMenu menu=new JPopupMenu();JMenuItem screenshot=new JMenuItem("截图…");screenshot.addActionListener(e->captureScreenshot());menu.add(screenshot);menu.addSeparator();if(!database){JMenu source=new JMenu("知识库启用");ButtonGroup group=new ButtonGroup();for(LocalKnowledge.Mode mode:LocalKnowledge.Mode.values()){JRadioButtonMenuItem item=new JRadioButtonMenuItem(mode.label,LocalKnowledge.mode()==mode);group.add(item);source.add(item);item.addActionListener(e->{try{LocalKnowledge.setMode(mode);setStatus("知识库："+mode.label);}catch(IOException ex){showError("设置知识库失败",ex);}});}menu.add(source);}JMenu thought=new JMenu("模型思考");ButtonGroup thinking=new ButtonGroup();
        for(boolean enabled:new boolean[]{true,false}){JRadioButtonMenuItem item=new JRadioButtonMenuItem(enabled?"开启思考":"关闭思考",config.isThinkingEnabled()==enabled);thinking.add(item);thought.add(item);item.addActionListener(e->{config=config.withThinking(enabled,config.getThinkingParameterFormat(),config.getThinkingCustomTemplate());syncThinkingCheckboxes();try{config.save();}catch(IOException ex){showError("保存思考设置失败",ex);}});}menu.add(thought);
        JMenu permissions=new JMenu("操作权限");ButtonGroup permissionGroup=new ButtonGroup();
        for(boolean auto:new boolean[]{false,true}){JRadioButtonMenuItem item=new JRadioButtonMenuItem(auto?"自动批准操作":"每次执行前确认",config.isAutoApproveAgentActions()==auto);permissionGroup.add(item);permissions.add(item);item.addActionListener(e->{config=config.withAutoApproveAgentActions(auto);try{config.save();}catch(IOException ex){showError("保存权限设置失败",ex);}});}menu.add(permissions);
        if(!database){
            if("office".equals(workspaceMode)){
            JMenu templates=new JMenu("办公模板");JMenuItem selectedPpt=new JMenuItem(projectPptTemplatePath.isEmpty()?"选择PPT作为参考模板…":"取消PPT模板："+new File(projectPptTemplatePath).getName());selectedPpt.addActionListener(e->{if(!projectPptTemplatePath.isEmpty()){projectPptTemplatePath="";setStatus("已取消PPT参考模板");return;}if(projectRoot==null){JOptionPane.showMessageDialog(applicationHost,"请先新建办公对话。");return;}JFileChooser picker=new JFileChooser(projectRoot);picker.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PowerPoint 模板","pptx","potx"));if(picker.showOpenDialog(applicationHost)!=JFileChooser.APPROVE_OPTION)return;try{java.nio.file.Path root=projectRoot.getCanonicalFile().toPath(),file=picker.getSelectedFile().getCanonicalFile().toPath();if(!file.startsWith(root)||!file.toString().toLowerCase(java.util.Locale.ROOT).matches(".*\\.(pptx|potx)$"))throw new IOException("请选择工作目录内的PPTX/POTX；外部模板可在“模板与离线素材管理”中导入。");projectPptTemplatePath=root.relativize(file).toString().replace('\\','/');setStatus("PPT参考模板："+projectPptTemplatePath);}catch(IOException ex){JOptionPane.showMessageDialog(applicationHost,ex.getMessage());}});templates.add(selectedPpt);templates.addSeparator();JMenu ppt=new JMenu("PPT"),word=new JMenu("Word"),excel=new JMenu("Excel");
            java.util.List<JCheckBoxMenuItem> presets=new java.util.ArrayList<>();
            for(String name:com.company.aicoding.office.OfficeTemplates.NAMES){JCheckBoxMenuItem item=new JCheckBoxMenuItem(name,name.equals(officeTemplate));presets.add(item);item.setToolTipText("再次点击可取消；未选择时按当前需求处理，不附加办公预设");item.addActionListener(e->{officeTemplate=item.isSelected()?name:"";for(JCheckBoxMenuItem other:presets)if(other!=item)other.setSelected(false);saveExtensionChoices();});if(name.startsWith("PPT"))ppt.add(item);else if(name.startsWith("Word"))word.add(item);else if(name.startsWith("Excel"))excel.add(item);else templates.add(item);}templates.addSeparator();templates.add(ppt);templates.add(word);templates.add(excel);menu.add(templates);
            JMenu localTemplates=new JMenu("本地真实模板");try{for(java.util.Map.Entry<String,String> entry:new com.company.aicoding.office.OfficeLibrary().list().entrySet()){String id="template:"+entry.getKey();JCheckBoxMenuItem item=new JCheckBoxMenuItem(entry.getKey().startsWith("local:")?entry.getKey().substring(6):entry.getValue().split("：")[0],id.equals(officeTemplate));item.setToolTipText(entry.getValue());presets.add(item);item.addActionListener(e->{officeTemplate=item.isSelected()?id:"";for(JCheckBoxMenuItem other:presets)if(other!=item)other.setSelected(false);saveExtensionChoices();});localTemplates.add(item);}}catch(IOException ex){localTemplates.setEnabled(false);}templates.add(localTemplates);JMenuItem library=new JMenuItem("模板与离线素材管理…");library.addActionListener(e->showExtensions("模板与素材"));templates.add(library);
            }
            JMenu skills=new JMenu("Skill技能");try{for(java.util.Map.Entry<String,String> entry:new com.company.aicoding.extension.SkillStore().list().entrySet()){JCheckBoxMenuItem item=new JCheckBoxMenuItem(com.company.aicoding.extension.SkillStore.displayName(entry.getKey()),selectedSkills.contains(entry.getKey()));item.setToolTipText(entry.getValue());item.addActionListener(e->{if(item.isSelected())selectedSkills.add(entry.getKey());else selectedSkills.remove(entry.getKey());saveExtensionChoices();});skills.add(item);}}catch(IOException ex){JMenuItem item=new JMenuItem("技能列表读取失败");item.setEnabled(false);skills.add(item);}skills.addSeparator();JMenuItem manage=new JMenuItem("导入与管理…");manage.addActionListener(e->showExtensions("Skill"));skills.add(manage);menu.add(skills);
            JMenu mcp=new JMenu("MCP服务");JCheckBoxMenuItem enabled=new JCheckBoxMenuItem("启用MCP工具",mcpEnabled);enabled.addActionListener(e->{mcpEnabled=enabled.isSelected();saveExtensionChoices();if(!mcpEnabled)agentToolRegistry.closeExtensions();});mcp.add(enabled);JMenuItem configure=new JMenuItem("配置与测试…");configure.addActionListener(e->showExtensions("MCP"));mcp.add(configure);menu.add(mcp);

        }
        JMenuItem webCapture = new JMenuItem("导入当前网页…");
        webCapture.addActionListener(event -> WebCaptureDialog.show(applicationHost,
                database ? databaseAttachments : codingAttachments, config.getMaxFileBytes(), config.getMaxContextChars()));
        menu.add(webCapture);
        return menu;
    }
    private void showExtensions(String tab){ExtensionsDialog dialog=new ExtensionsDialog(this,selectedSkills,()->{saveExtensionChoices();agentToolRegistry.closeExtensions();});dialog.selectTab(tab);dialog.setVisible(true);}

    private void syncThinkingCheckboxes() {
        if (codingThinkingBox != null) codingThinkingBox.setSelected(config.isThinkingEnabled());
        if (databaseThinkingBox != null) databaseThinkingBox.setSelected(config.isThinkingEnabled());
    }
    private File extensionChoicesFile(){return new File(AppConfig.DEFAULT_FILE.getParentFile(),"office".equals(workspaceMode)?"composer-office.properties":"composer.properties");}
    private void loadExtensionChoices(){try(java.io.InputStream in=new java.io.FileInputStream(extensionChoicesFile())){java.util.Properties p=new java.util.Properties();p.load(in);String template=p.getProperty("template",officeTemplate);if(com.company.aicoding.office.OfficeTemplates.validChoice(template))officeTemplate=template;mcpEnabled=Boolean.parseBoolean(p.getProperty("mcp","false"));for(String name:p.getProperty("skills","").split(","))if(name.matches("[A-Za-z0-9_-]{1,100}"))selectedSkills.add(name);}catch(IOException ignored){}}
    private void saveExtensionChoices(){try{File file=extensionChoicesFile();java.nio.file.Files.createDirectories(file.toPath().getParent());java.util.Properties p=new java.util.Properties();p.setProperty("template",officeTemplate);p.setProperty("mcp",String.valueOf(mcpEnabled));p.setProperty("skills",String.join(",",selectedSkills));try(java.io.OutputStream out=new java.io.FileOutputStream(file)){p.store(out,"Composer choices");}}catch(IOException ex){setStatus("选择已生效，但保存失败："+ex.getMessage());}}

    private void styleConversationInputPanel(JPanel panel) {
        panel.setBackground(PANEL_BACKGROUND);
        panel.setBorder(BorderFactory.createCompoundBorder(new WorkspaceBorder(), BorderFactory.createEmptyBorder(8, 10, 8, 10)));
    }

    private void appendAssistantAvatar(StyledDocument document, boolean latest) throws BadLocationException {
        String title="灵犀"+(latest?"  （最新）":"");
        JLabel identity=new JLabel(title,MascotAssets.avatar(UIScale.scale(26)),javax.swing.SwingConstants.LEFT);
        Font base=UIManager.getFont("Label.font");if(base!=null)identity.setFont(base.deriveFont(Font.BOLD,(float)scaledRichTextSize(14)));
        identity.setForeground(new Color(66,95,138));identity.setOpaque(false);identity.setVerticalAlignment(javax.swing.SwingConstants.CENTER);
        identity.setBorder(BorderFactory.createEmptyBorder(1,0,1,0));
        SimpleAttributeSet component=new SimpleAttributeSet();StyleConstants.setComponent(component,identity);
        document.insertString(document.getLength()," ",component);document.insertString(document.getLength(),"\n",null);
    }

    private void insertEmptyConversationGuide(StyledDocument document) throws BadLocationException {
        SimpleAttributeSet style=conversationTextStyle(new Color(111,120,133),Color.WHITE,13,false);
        document.insertString(document.getLength(),"office".equals(workspaceMode)?"今天要处理什么办公任务？\n\n撰写报告、制作 Word / Excel / PPT，或整理资料。\n粘贴或拖入文件后开始，右侧可预览生成的文档。":"今天想完成什么？\n\n描述需求，或粘贴截图、拖入文件开始对话。\n项目文件的勾选内容会作为持续参考。",style);
    }

    private void styleLinkButton(JButton button) {
        button.setForeground(PRIMARY_COLOR);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setFocusPainted(false);
        button.setMargin(new Insets(2, 4, 2, 4));
        button.setCursor(Cursor.getPredefinedCursor(12));
    }

    private void installMessageInputActions() {
        InputMap inputMap = requirementArea.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actionMap = requirementArea.getActionMap();
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send-message");
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK), "insert-line-break");
        actionMap.put("send-message", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                generateChanges();
            }
        });
        actionMap.put("insert-line-break", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                requirementArea.replaceSelection("\n");
            }
        });
    }

    private void installDatabaseMessageInputActions() {
        InputMap inputMap = databaseRequirementArea.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actionMap = databaseRequirementArea.getActionMap();
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send-database-message");
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK),
                "insert-database-line-break");
        actionMap.put("send-database-message", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sendDatabaseQuery();
            }
        });
        actionMap.put("insert-database-line-break", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                databaseRequirementArea.replaceSelection("\n");
            }
        });
    }

    private void chooseProject() {
        chooseProject(false);
    }

    private void chooseProject(boolean add) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle(add ? "选择要绑定的本地目录" : "选择项目目录");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        final File selectedDirectory = chooser.getSelectedFile();
        try {
            String alias = null;
            if (add) {
                File selected = selectedDirectory.getCanonicalFile();
                String existingName = projectStore.loadProjects().stream()
                        .filter(project -> selected.equals(new File(project.getPath())))
                        .map(ProjectRecord::getName).findFirst().orElse("");
                alias = (String)JOptionPane.showInputDialog(applicationHost, "项目名称（可选，留空使用目录名）",
                        "添加项目", JOptionPane.PLAIN_MESSAGE, null, null, existingName);
                if (alias == null) return;
            }
            ProjectRecord record = projectStore.addOrUpdateProject(selectedDirectory, alias);
            refreshProjectList();
            openProject(record);
        } catch (Exception ex) {
            showError("打开项目失败", ex);
        }
    }

    private void openProject(ProjectRecord record) {
        if(!loadingWorkspace&&record!=null){try{List<ConversationRecord> chats=projectStore.loadStartedConversations(record.getId());if(chats.isEmpty())startConversationIn(record);else activateConversation(record,chats.get(0));}catch(Exception ex){showError("打开项目失败",ex);}return;}

        if (record == null) {
            return;
        }
        if(currentWorker!=null&&!currentWorker.isDone()){
            if(currentProject!=null&&currentProject.getId().equals(record.getId())){cardLayout.show(cardPanel,"workspace");activeCard="workspace";setBusy(true,null);updateConversationArea();return;}
            JOptionPane.showMessageDialog(applicationHost,"当前项目仍在执行任务，请返回当前项目查看或中断，再打开其他项目。");return;
        }
        if(officePreview!=null&&!officePreview.confirmDiscard())return;
        currentProject = record;
        loadProjectConversations(record);
        if (terminalArea != null) {
            terminalArea.setText("项目：" + record.getPath() + "\n命令输出会显示在这里。\n");
        }
        resetLiveOutput("等待模型请求");
        updateConversationArea();
        cardLayout.show(cardPanel, "workspace");
        activeCard = "workspace";
        com.company.aicoding.account.UsageTracker.setWorkspace("workspace".equals(activeCard)&&"office".equals(workspaceMode)?"office":activeCard);
        loadProject(new File(record.getPath()), "正在扫描项目...", "项目扫描完成", "project_selected");
    }

    private void loadProjectConversations(ProjectRecord project) {
        try {
            List<ConversationRecord> conversations = projectStore.loadConversations(project.getId());
            currentConversation = conversations.isEmpty() ? null : conversations.get(0);
            refreshConversationList(conversations, currentConversation == null ? null : currentConversation.getId());
            loadCurrentConversation();
        } catch (Exception ex) {
            currentConversation = null;
            conversationMessages = new ArrayList<ConversationMessage>();
            conversationSummary = "";
            refreshConversationList(new ArrayList<ConversationRecord>(), null);
            auditLogger.log("conversation_load_failed", "type=" + ex.getClass().getName());
        }
    }

    private void refreshConversationList(List<ConversationRecord> conversations, String selectedId) {
        if (conversationListButton == null) {
            return;
        }
        availableConversations = conversations == null
                ? new ArrayList<ConversationRecord>() : new ArrayList<ConversationRecord>(conversations);
        if (currentConversation != null) {
            conversationListButton.setToolTipText("当前对话：" + currentConversation.getTitle()
                    + "。点击可切换、新建、删除或打开回收站。");
        } else {
            conversationListButton.setToolTipText("点击可切换、新建、删除对话，或打开回收站。");
        }
    }

    private void createNewConversation() {
        if(!loadingWorkspace){startConversationIn(currentProject);return;}

        if (currentProject == null) {
            JOptionPane.showMessageDialog(applicationHost, "请先进入一个项目。");
            return;
        }
        if (currentWorker != null && !currentWorker.isDone()) {
            JOptionPane.showMessageDialog(applicationHost, "当前任务运行中，结束或中断后再新建对话。");
            return;
        }
        try {
            saveConversationState();
            currentConversation = projectStore.createConversation(currentProject.getId(), "新对话");
            conversationMessages = new ArrayList<ConversationMessage>();
            conversationSummary = "";
            refreshConversationList(modeConversations(currentProject.getId()),
                    currentConversation.getId());
            clearAiResult();
            updateConversationArea();
            setStatus("已新建对话");
            auditLogger.log("conversation_created", "project=" + currentProject.getPath());
        } catch (Exception ex) {
            showError("新建对话失败", ex);
        }
    }

    private void moveCurrentConversationToRecycleBin() {
        if (currentProject == null || currentConversation == null) {
            return;
        }
        if (currentWorker != null && !currentWorker.isDone()) {
            JOptionPane.showMessageDialog(applicationHost, "当前任务运行中，结束或中断后再删除对话。");
            return;
        }
        int option = JOptionPane.showConfirmDialog(applicationHost,
                "删除对话“" + currentConversation.getTitle() + "”？\n删除后可在回收站恢复。",
                "删除对话", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (option != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            ConversationRecord deleted = currentConversation;
            saveConversationState();
            projectStore.archiveConversation(currentProject.getId(), deleted.getId());
            List<ConversationRecord> conversations = modeConversations(currentProject.getId());
            currentConversation = conversations.isEmpty() ? null : conversations.get(0);
            loadCurrentConversation();
            refreshConversationList(conversations, currentConversation == null ? null : currentConversation.getId());
            clearAiResult();
            updateConversationArea();
            setStatus("已删除对话，可在回收站恢复：" + deleted.getTitle());
            auditLogger.log("conversation_moved_to_recycle_bin", "project=" + currentProject.getPath()
                    + " conversation=" + deleted.getId());
        } catch (Exception ex) {
            showError("删除对话失败", ex);
        }
    }

    private void openConversationArchive() {
        if (currentProject == null) {
            return;
        }
        final List<ConversationRecord> archived = projectStore.loadArchivedConversations(currentProject.getId());
        if (archived.isEmpty()) {
            JOptionPane.showMessageDialog(applicationHost, "回收站为空。");
            return;
        }
        final JDialog dialog = new JDialog(this, "回收站", true);
        dialog.setLayout(new BorderLayout(8, 8));
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.add(new JLabel("已删除的对话会保留全部消息和上下文，可随时恢复。"), BorderLayout.NORTH);
        final JList<ConversationRecord> archivedList = new JList<ConversationRecord>(
                new DefaultListModel<ConversationRecord>());
        DefaultListModel<ConversationRecord> model = (DefaultListModel<ConversationRecord>) archivedList.getModel();
        for (ConversationRecord conversation : archived) {
            model.addElement(conversation);
        }
        archivedList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        archivedList.setSelectedIndex(0);
        dialog.add(new JScrollPane(archivedList), BorderLayout.CENTER);
        JButton restoreButton = new JButton("恢复所选对话");
        restoreButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                ConversationRecord selected = archivedList.getSelectedValue();
                if (selected == null) {
                    return;
                }
                try {
                    projectStore.restoreConversation(currentProject.getId(), selected.getId());
                    List<ConversationRecord> conversations = modeConversations(currentProject.getId());
                    refreshConversationList(conversations, currentConversation == null ? null : currentConversation.getId());
                    setStatus("已恢复对话：" + selected.getTitle());
                    auditLogger.log("conversation_restored", "project=" + currentProject.getPath()
                            + " conversation=" + selected.getId());
                    dialog.dispose();
                } catch (Exception ex) {
                    showError("恢复对话失败", ex);
                }
            }
        });
        JButton closeButton = new JButton("关闭");
        closeButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.add(restoreButton);
        actions.add(closeButton);
        dialog.add(actions, BorderLayout.SOUTH);
        dialog.setSize(420, 280);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void switchConversation(ConversationRecord conversation) {
        if(!loadingWorkspace&&conversation!=null&&currentProject!=null){activateConversation(currentProject,conversation);return;}

        if (currentProject == null || conversation == null) {
            return;
        }
        if (currentConversation != null && conversation.getId().equals(currentConversation.getId())) {
            return;
        }
        saveConversationState();
        currentConversation = conversation;
        loadCurrentConversation();
        clearAiResult();
        updateConversationArea();
        setStatus("已切换对话：" + conversation.getTitle());
    }

    private void showConversationListMenu() {
        if (conversationListButton == null || currentProject == null) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        JMenuItem newItem = new JMenuItem("＋ 新建对话");
        newItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                createNewConversation();
            }
        });
        menu.add(newItem);
        JMenuItem deleteItem = new JMenuItem("删除当前对话");
        deleteItem.setEnabled(currentConversation != null);
        deleteItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                moveCurrentConversationToRecycleBin();
            }
        });
        menu.add(deleteItem);
        JMenuItem recycleBinItem = new JMenuItem("回收站");
        recycleBinItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openConversationArchive();
            }
        });
        menu.add(recycleBinItem);
        if (!availableConversations.isEmpty()) {
            menu.addSeparator();
            for (final ConversationRecord conversation : availableConversations) {
                String title = conversation.getTitle() == null || conversation.getTitle().trim().length() == 0
                        ? "未命名对话" : conversation.getTitle().trim();
                JMenuItem conversationItem = new JMenuItem((currentConversation != null
                        && conversation.getId().equals(currentConversation.getId()) ? "● " : "   ") + title);
                conversationItem.addActionListener(new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        switchConversation(conversation);
                    }
                });
                menu.add(conversationItem);
            }
        }
        menu.show(conversationListButton, 0, conversationListButton.getHeight());
    }

    private void loadCurrentConversation() {
        codingAttachments.setScope(currentProject == null || currentConversation == null ? "initial" : currentProject.getId() + "/" + currentConversation.getId());
        if (currentProject == null || currentConversation == null) {
            conversationMessages = new ArrayList<ConversationMessage>();
            conversationSummary = "";
            return;
        }
        conversationMessages = projectStore.loadConversation(currentProject.getId(), currentConversation.getId());
        clearLoadedToolTrace(conversationMessages);
        conversationSummary = projectStore.loadConversationSummary(currentProject.getId(), currentConversation.getId());
    }

    private void refreshProject() {
        if (projectRoot == null) {
            JOptionPane.showMessageDialog(applicationHost, "请先选择项目目录。");
            return;
        }
        loadProject(projectRoot, "正在刷新项目...", "项目刷新完成", "project_refreshed");
    }

    private void loadProject(final File selectedDirectory, String busyMessage, final String doneMessage, final String logEvent) {
        final Set<String> expandedPaths = snapshotExpandedTreePaths(selectedDirectory);
        setBusy(true, busyMessage);
        new SwingWorker<FileNode, Void>() {
            @Override
            protected FileNode doInBackground() throws Exception {
                return projectScanner.scan(selectedDirectory);
            }

            @Override
            protected void done() {
                try {
                    File nextRoot=selectedDirectory.getCanonicalFile();
                    if(projectRoot==null||!projectRoot.equals(nextRoot)){commandExecutor.stopAllSessions();interactiveExecutor.stopAllSessions();terminalDock.clear();officePreview.clear();officeContainer.setVisible(false);officeSplit.setDividerSize(0);previewDismissed=false;}
                    projectRoot = nextRoot;
                    if (currentProject != null) {
                        currentProject = projectStore.addOrUpdateProject(projectRoot);
                    }
                    setTreeRoot(get(), expandedPaths);
                    sidebarScannedRoot = projectRoot;
                    projectLabel.setText("项目路径：" + projectRoot.getAbsolutePath());
                    projectLabel.setToolTipText(projectRoot.getAbsolutePath());
                    generateButton.setEnabled(true);
                    newFolderButton.setEnabled(true);
                    newFileButton.setEnabled(true);
                    refreshButton.setEnabled(true);
                    attachmentButton.setEnabled(true);
                    messageAttachmentButton.setEnabled(true);
                    conversationListButton.setEnabled(true);
                    setStatus(doneMessage);
                    auditLogger.log(logEvent, "root=" + projectRoot.getAbsolutePath());
                } catch (Exception ex) {
                    showError("扫描项目失败", ex);
                } finally {
                    setBusy(false, null);
                }
            }
        }.execute();
    }

    private void createFolder() {
        if (projectRoot == null) {
            JOptionPane.showMessageDialog(applicationHost, "请先选择项目目录。");
            return;
        }
        String name = JOptionPane.showInputDialog(applicationHost, "文件夹名：", "新建文件夹", JOptionPane.PLAIN_MESSAGE);
        if (name == null) {
            return;
        }
        try {
            File directory = selectedEffectiveDirectory();
            File created = projectFileService.createFolder(projectRoot, directory, name);
            auditLogger.log("folder_created", "path=" + projectRoot.toURI().relativize(created.toURI()).getPath());
            setStatus("已创建文件夹：" + created.getName());
            refreshProject();
        } catch (Exception ex) {
            showError("新建文件夹失败", ex);
        }
    }

    private void createFile() {
        if (projectRoot == null) {
            JOptionPane.showMessageDialog(applicationHost, "请先选择项目目录。");
            return;
        }
        String name = JOptionPane.showInputDialog(applicationHost,
                "文件名（例如 note.txt、script.py、index.html）：", "新建文件", JOptionPane.PLAIN_MESSAGE);
        if (name == null) {
            return;
        }
        try {
            File directory = selectedEffectiveDirectory();
            File created = projectFileService.createFile(projectRoot, directory, name);
            String relativePath = projectRoot.toURI().relativize(created.toURI()).getPath();
            auditLogger.log("file_created", "path=" + relativePath);
            setStatus("已创建文件：" + relativePath);
            refreshProject();
            if (!projectScanner.isSupportedCodeFile(created)) {
                JOptionPane.showMessageDialog(applicationHost,
                        "文件已创建，但当前文件树只显示代码/文本类型，可能不会出现在列表中。");
            }
        } catch (Exception ex) {
            showError("新建文件失败", ex);
        }
    }

    private File selectedEffectiveDirectory() throws Exception {
        File selected = selectedTreeFile();
        return projectFileService.effectiveDirectory(projectRoot, selected);
    }

    private File selectedTreeFile() {
        TreePath path = fileTree.getSelectionPath();
        if (path == null) {
            return projectRoot;
        }
        Object component = path.getLastPathComponent();
        if (!(component instanceof DefaultMutableTreeNode)) {
            return projectRoot;
        }
        Object userObject = ((DefaultMutableTreeNode) component).getUserObject();
        if (!(userObject instanceof FileNode)) {
            return projectRoot;
        }
        return ((FileNode) userObject).getFile();
    }

    private FileNode selectedFileNode() {
        TreePath path = fileTree.getSelectionPath();
        if (path == null) {
            return null;
        }
        Object component = path.getLastPathComponent();
        if (!(component instanceof DefaultMutableTreeNode)) {
            return null;
        }
        Object userObject = ((DefaultMutableTreeNode) component).getUserObject();
        return userObject instanceof FileNode ? (FileNode) userObject : null;
    }

    private void selectTreePath(TreePath path) {
        fileTree.setSelectionPath(path);
        fileTree.scrollPathToVisible(path);
    }

    private void maybeShowTreeMenu(MouseEvent event) {
        if (!event.isPopupTrigger()) {
            return;
        }
        TreePath path = fileTree.getPathForLocation(event.getX(), event.getY());
        if (path != null) {
            selectTreePath(path);
        }
        showTreeMenu(event.getX(), event.getY());
    }

    private void showTreeMenu(int x, int y) {
        final FileNode node = selectedFileNode();
        JPopupMenu menu = new JPopupMenu();
        JMenuItem openLocationItem = new JMenuItem("打开文件所在目录");
        openLocationItem.setEnabled(node != null);
        openLocationItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openSelectedLocation();
            }
        });
        JMenuItem newFolderItem = new JMenuItem("新建文件夹");
        newFolderItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                createFolder();
            }
        });
        JMenuItem newFileItem = new JMenuItem("新建文件");
        newFileItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                createFile();
            }
        });
        JMenuItem refreshItem = new JMenuItem("刷新");
        refreshItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                refreshProject();
            }
        });
        JMenuItem copyItem = new JMenuItem("复制");
        copyItem.setEnabled(node != null);
        copyItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copySelected(false);
            }
        });
        JMenuItem cutItem = new JMenuItem("剪切");
        cutItem.setEnabled(node != null && !node.getFile().equals(projectRoot));
        cutItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copySelected(true);
            }
        });
        JMenuItem pasteItem = new JMenuItem("粘贴");
        pasteItem.setEnabled(clipboardFile != null && projectRoot != null);
        pasteItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                pasteClipboard();
            }
        });
        JMenuItem renameItem = new JMenuItem("重命名");
        renameItem.setEnabled(node != null && !node.getFile().equals(projectRoot));
        renameItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                renameSelected();
            }
        });
        JMenuItem deleteItem = new JMenuItem("删除");
        deleteItem.setEnabled(node != null && !node.getFile().equals(projectRoot));
        deleteItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteSelected();
            }
        });

        if(node!=null&&!node.isDirectory()&&node.getFile().getName().toLowerCase(java.util.Locale.ROOT).matches(".*\\.(pptx|potx)$")){
            JMenuItem useTemplate=new JMenuItem(node.getRelativePath().equals(projectPptTemplatePath)?"取消作为PPT模板":"作为PPT参考模板");useTemplate.addActionListener(e->{projectPptTemplatePath=node.getRelativePath().equals(projectPptTemplatePath)?"":node.getRelativePath();setStatus(projectPptTemplatePath.isEmpty()?"已取消PPT参考模板":"PPT参考模板："+projectPptTemplatePath+"；制作时创建新副本");});menu.add(useTemplate);
        }
        menu.add(buildOpenWithMenu(node));
        menu.add(openLocationItem);
        if (node != null && node.getFile().isFile() && OfficePreviewPanel.supports(node.getFile())) {
            File document = node.getFile();
            JMenuItem previewDocument = new JMenuItem("在智码中预览");
            previewDocument.addActionListener(e -> openOfficePreview(document, true));
            menu.add(previewDocument);
            JMenuItem openDocument = new JMenuItem("用系统默认应用打开");
            openDocument.addActionListener(e -> {
                try {
                    Desktop.getDesktop().open(document);
                } catch (Exception ex) {
                    showError("打开文档失败", ex);
                }
            });
            menu.add(openDocument);
            JMenuItem chooseDocumentApp = new JMenuItem("选择本机 Office / WPS…");
            chooseDocumentApp.addActionListener(e -> showSystemOpenWithPicker(document));
            menu.add(chooseDocumentApp);
        }
        menu.addSeparator();
        menu.add(newFolderItem);
        menu.add(newFileItem);
        menu.add(refreshItem);
        menu.addSeparator();
        menu.add(copyItem);
        menu.add(cutItem);
        menu.add(pasteItem);
        menu.add(renameItem);
        menu.addSeparator();
        menu.add(deleteItem);
        menu.show(fileTree, x, y);
    }

    private JMenu buildOpenWithMenu(final FileNode node) {
        JMenu openWithMenu = new JMenu("打开方式");
        boolean fileSelected = node != null && !node.isDirectory();
        openWithMenu.setEnabled(fileSelected);
        if (!fileSelected) {
            return openWithMenu;
        }
        final File selectedFile = node.getFile();
        JMenuItem internalEditorItem = new JMenuItem("东曜·灵犀内置编辑器");
        internalEditorItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                TreePath path = fileTree.getSelectionPath();
                if (path != null) {
                    openFileEditor(path);
                }
            }
        });
        JMenuItem notepadItem = new JMenuItem("记事本");
        notepadItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openWithExecutable(selectedFile, new File("notepad.exe"), "记事本");
            }
        });
        openWithMenu.add(internalEditorItem);
        openWithMenu.add(notepadItem);

        List<ExternalEditor> editors = discoverExternalEditors();
        if (!editors.isEmpty()) {
            openWithMenu.addSeparator();
            for (final ExternalEditor editor : editors) {
                JMenuItem editorItem = new JMenuItem(editor.name);
                editorItem.addActionListener(new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        openWithExecutable(selectedFile, editor.executable, editor.name);
                    }
                });
                openWithMenu.add(editorItem);
            }
        }
        openWithMenu.addSeparator();
        JMenuItem moreApplicationsItem = new JMenuItem("更多软件…");
        moreApplicationsItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showSystemOpenWithPicker(selectedFile);
            }
        });
        openWithMenu.add(moreApplicationsItem);
        return openWithMenu;
    }

    private void showSystemOpenWithPicker(File file) {
        try {
            // Use Windows' own registered-application picker as a fallback.  It includes
            // applications such as HBuilder that do not live in standard IDE directories.
            new ProcessBuilder("rundll32.exe", "shell32.dll,OpenAs_RunDLL", file.getCanonicalPath()).start();
        } catch (Exception ex) {
            showError("无法打开 Windows 的应用选择窗口", ex);
        }
    }

    private void openWithExecutable(File file, File executable, String editorName) {
        try {
            if (executable == null || executable.getPath().indexOf(File.separatorChar) < 0) {
                new ProcessBuilder(executable == null ? "notepad.exe" : executable.getPath(), file.getCanonicalPath()).start();
            } else {
                new ProcessBuilder(executable.getCanonicalPath(), file.getCanonicalPath()).start();
            }
            setStatus("已使用 " + editorName + " 打开：" + file.getName());
        } catch (Exception ex) {
            showError("无法使用 " + editorName + " 打开文件", ex);
        }
    }

    private List<ExternalEditor> discoverExternalEditors() {
        List<ExternalEditor> editors = new ArrayList<ExternalEditor>();
        Set<String> seenPaths = new HashSet<String>();
        File programFiles = environmentFolder("ProgramFiles");
        File programFilesX86 = environmentFolder("ProgramFiles(x86)");
        File localAppData = environmentFolder("LOCALAPPDATA");

        addExternalEditor(editors, seenPaths, "Visual Studio Code", firstExistingFile(
                fileUnder(localAppData, "Programs", "Microsoft VS Code", "Code.exe"),
                fileUnder(programFiles, "Microsoft VS Code", "Code.exe"),
                fileUnder(programFilesX86, "Microsoft VS Code", "Code.exe"),
                findVisualStudioCodeOnPath(), findExecutableOnPath("Code.exe")));
        addExternalEditor(editors, seenPaths, "Visual Studio", firstExistingFile(
                findExecutableBelow(fileUnder(programFiles, "Microsoft Visual Studio"), "devenv.exe", 5),
                findExecutableBelow(fileUnder(programFilesX86, "Microsoft Visual Studio"), "devenv.exe", 5)));
        addExternalEditor(editors, seenPaths, "IntelliJ IDEA", firstExistingFile(
                findExecutableBelow(fileUnder(programFiles, "JetBrains"), "idea64.exe", 4),
                findExecutableBelow(fileUnder(localAppData, "JetBrains", "Toolbox", "apps"), "idea64.exe", 5),
                findExecutableOnPath("idea64.exe")));
        addExternalEditor(editors, seenPaths, "Eclipse", firstExistingFile(
                fileUnder(programFiles, "eclipse", "eclipse.exe"),
                new File("C:\\eclipse\\eclipse.exe"), findExecutableOnPath("eclipse.exe")));
        addExternalEditor(editors, seenPaths, "Notepad++", firstExistingFile(
                fileUnder(programFiles, "Notepad++", "notepad++.exe"),
                fileUnder(programFilesX86, "Notepad++", "notepad++.exe"), findExecutableOnPath("notepad++.exe")));
        return editors;
    }

    private File environmentFolder(String variable) {
        String path = System.getenv(variable);
        return path == null || path.trim().isEmpty() ? null : new File(path);
    }

    private File fileUnder(File base, String... parts) {
        if (base == null) {
            return null;
        }
        File result = base;
        for (String part : parts) {
            result = new File(result, part);
        }
        return result;
    }

    private File firstExistingFile(File... candidates) {
        for (File candidate : candidates) {
            if (candidate != null && candidate.isFile()) {
                return candidate;
            }
        }
        return null;
    }

    private File findExecutableOnPath(String executableName) {
        String path = System.getenv("PATH");
        if (path == null) {
            return null;
        }
        String[] folders = path.split(Pattern.quote(File.pathSeparator));
        for (String folder : folders) {
            File candidate = new File(folder, executableName);
            if (candidate.isFile()) {
                return candidate;
            }
        }
        return null;
    }

    private File findVisualStudioCodeOnPath() {
        File directExecutable = findExecutableOnPath("Code.exe");
        if (directExecutable != null) {
            return directExecutable;
        }
        // VS Code adds its bin folder to PATH as code.cmd.  This also covers portable
        // installations on another drive, where no standard Program Files path exists.
        File commandScript = firstExistingFile(findExecutableOnPath("code.cmd"), findExecutableOnPath("code.bat"));
        if (commandScript == null || commandScript.getParentFile() == null
                || commandScript.getParentFile().getParentFile() == null) {
            return null;
        }
        return firstExistingFile(new File(commandScript.getParentFile().getParentFile(), "Code.exe"));
    }

    private File findExecutableBelow(File root, String executableName, int maxDepth) {
        if (root == null || !root.isDirectory() || maxDepth < 0) {
            return null;
        }
        File direct = new File(root, executableName);
        if (direct.isFile()) {
            return direct;
        }
        if (maxDepth == 0) {
            return null;
        }
        File[] children = root.listFiles();
        if (children == null) {
            return null;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                File found = findExecutableBelow(child, executableName, maxDepth - 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private void addExternalEditor(List<ExternalEditor> editors, Set<String> seenPaths, String name, File executable) {
        if (executable == null) {
            return;
        }
        try {
            String path = executable.getCanonicalPath().toLowerCase();
            if (seenPaths.add(path)) {
                editors.add(new ExternalEditor(name, executable));
            }
        } catch (IOException ignored) {
            // A disappearing installation is simply omitted from the optional menu.
        }
    }

    private static final class ExternalEditor {
        private final String name;
        private final File executable;

        private ExternalEditor(String name, File executable) {
            this.name = name;
            this.executable = executable;
        }
    }

    private void installTreeKeyboardActions() {
        InputMap inputMap = fileTree.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actionMap = fileTree.getActionMap();
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_C, InputEvent.CTRL_DOWN_MASK), "copy");
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_X, InputEvent.CTRL_DOWN_MASK), "cut");
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_V, InputEvent.CTRL_DOWN_MASK), "paste");
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete");
        inputMap.put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "rename");
        actionMap.put("copy", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copySelected(false);
            }
        });
        actionMap.put("cut", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copySelected(true);
            }
        });
        actionMap.put("paste", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                pasteClipboard();
            }
        });
        actionMap.put("delete", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteSelected();
            }
        });
        actionMap.put("rename", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                renameSelected();
            }
        });
    }

    private void copySelected(boolean cut) {
        FileNode node = selectedFileNode();
        if (node == null || projectRoot == null) {
            return;
        }
        if (cut && node.getFile().equals(projectRoot)) {
            JOptionPane.showMessageDialog(applicationHost, "不能剪切项目根目录。");
            return;
        }
        clipboardFile = node.getFile();
        clipboardCut = cut;
        setStatus((cut ? "已剪切：" : "已复制：") + node.getRelativePath());
    }

    private void pasteClipboard() {
        if (projectRoot == null || clipboardFile == null) {
            return;
        }
        try {
            File targetDirectory = selectedEffectiveDirectory();
            File result;
            if (clipboardCut) {
                result = projectFileService.moveToDirectory(projectRoot, clipboardFile, targetDirectory);
                clipboardFile = null;
                clipboardCut = false;
                auditLogger.log("file_moved", "path=" + projectRoot.toURI().relativize(result.toURI()).getPath());
                setStatus("已移动到：" + projectRoot.toURI().relativize(result.toURI()).getPath());
            } else {
                result = projectFileService.copyToDirectory(projectRoot, clipboardFile, targetDirectory);
                auditLogger.log("file_copied", "path=" + projectRoot.toURI().relativize(result.toURI()).getPath());
                setStatus("已复制到：" + projectRoot.toURI().relativize(result.toURI()).getPath());
            }
            refreshProject();
        } catch (Exception ex) {
            showError("粘贴失败", ex);
        }
    }

    private void renameSelected() {
        FileNode node = selectedFileNode();
        if (node == null || node.getFile().equals(projectRoot)) {
            return;
        }
        String name = JOptionPane.showInputDialog(applicationHost, "新名称：", node.getFile().getName());
        if (name == null) {
            return;
        }
        try {
            File renamed = projectFileService.rename(projectRoot, node.getFile(), name);
            auditLogger.log("file_renamed", "path=" + projectRoot.toURI().relativize(renamed.toURI()).getPath());
            setStatus("已重命名：" + renamed.getName());
            refreshProject();
        } catch (Exception ex) {
            showError("重命名失败", ex);
        }
    }

    private void deleteSelected() {
        FileNode node = selectedFileNode();
        if (node == null || node.getFile().equals(projectRoot)) {
            return;
        }
        int option = JOptionPane.showConfirmDialog(applicationHost,
                "确认删除：" + node.getRelativePath() + "？\n删除文件夹会同时删除其中内容。",
                "确认删除", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (option != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            projectFileService.delete(projectRoot, node.getFile());
            auditLogger.log("file_deleted", "path=" + node.getRelativePath());
            setStatus("已删除：" + node.getRelativePath());
            refreshProject();
        } catch (Exception ex) {
            showError("删除失败", ex);
        }
    }

    private void openSelectedLocation() {
        FileNode node = selectedFileNode();
        if (node == null || projectRoot == null) {
            return;
        }
        try {
            if (!Desktop.isDesktopSupported()) {
                throw new IOException("当前系统不支持打开文件目录。");
            }
            File canonicalRoot = projectRoot.getCanonicalFile();
            File selected = node.getFile().getCanonicalFile();
            FileContextReader.ensureInsideRoot(canonicalRoot, selected);
            File directory = selected.isDirectory() ? selected : selected.getParentFile();
            if (directory == null || !directory.isDirectory()) {
                throw new IOException("文件所在目录不存在：" + node.getRelativePath());
            }
            FileContextReader.ensureInsideRoot(canonicalRoot, directory.getCanonicalFile());
            Desktop.getDesktop().open(directory);
            setStatus("已打开目录：" + directory.getAbsolutePath());
        } catch (Exception ex) {
            showError("打开文件所在目录失败", ex);
        }
    }

    private void importAttachments() {
        codingAttachments.chooseFiles();
    }

    private void openSettings() {
        SettingsDialog dialog = new SettingsDialog(applicationHost, config);
        dialog.setVisible(true);
        if (!dialog.isApproved()) {
            return;
        }
        try {
            AppConfig updated = dialog.getConfig();
            if (anyConversationRunning() && (!updated.getModel().equals(config.getModel())
                    || !updated.getApiBaseUrl().equals(config.getApiBaseUrl())
                    || !updated.getApiKey().equals(config.getApiKey()))) {
                setStatus("请先结束正在执行的任务，再更改模型连接。");
                return;
            }
            ModelConnectionHistory.remember(updated, config);
            saveSharedModelConfig(updated);
            setStatus("设置已保存：" + config.getApiBaseUrl() + " / " + config.getModel());
            auditLogger.log("settings_saved", "baseUrl=" + config.getApiBaseUrl() + " model=" + config.getModel()
                    + " timeoutSeconds=" + config.getTimeoutSeconds());
        } catch (Exception ex) {
            showError("保存设置失败", ex);
        }
    }

    private void openDatabaseSettings() {
        DatabaseSettingsDialog dialog = new DatabaseSettingsDialog(applicationHost, config);
        dialog.setVisible(true);
        if (!dialog.isApproved()) {
            return;
        }
        try {
            AppConfig previous = config;
            AppConfig selected = dialog.getConfig();
            selected.save();
            config = selected;
            updateDatabaseConnectionLabel();
            syncThinkingCheckboxes();
            refreshDatabaseObjectTree("");
            setStatus("数据库连接设置已保存");
            try {
                com.company.aicoding.config.DatabaseConnectionHistory.remember(selected, previous);
            } catch (Exception historyError) {
                setStatus("连接设置已保存，历史记录保存失败");
            }
            auditLogger.log("database_settings_saved", "enabled=" + config.isDatabaseEnabled()
                    + " url=" + config.getDatabaseJdbcUrl());
        } catch (Exception ex) {
            showError("保存数据库连接设置失败", ex);
        }
    }

    private void openBackupManager() {
        if (projectRoot == null) {
            JOptionPane.showMessageDialog(applicationHost, "请先选择项目目录。");
            return;
        }
        BackupManagerDialog dialog = new BackupManagerDialog(this, backupService, projectRoot);
        dialog.setVisible(true);
        if (dialog.isRestored()) {
            setStatus("备份已恢复，请回到 IDEA 查看本地文件。");
            auditLogger.log("backup_manager_restore", "project=" + projectRoot.getAbsolutePath());
        }
    }

    private void setTreeRoot(FileNode rootNode) {
        setTreeRoot(rootNode, new LinkedHashSet<String>());
    }

    private void setTreeRoot(FileNode rootNode, Set<String> expandedPaths) {
        DefaultMutableTreeNode swingRoot = buildSwingNode(rootNode);
        treeModel = new DefaultTreeModel(swingRoot);
        fileTree.putClientProperty("recentRoot", currentProject != null && projectStore.isRecentProject(currentProject));
        fileTree.setModel(treeModel);
        fileTree.setRootVisible(true);
        restoreExpandedPaths(expandedPaths);
    }

    private DefaultMutableTreeNode buildSwingNode(FileNode fileNode) {
        DefaultMutableTreeNode treeNode = new DefaultMutableTreeNode(fileNode);
        for (FileNode child : fileNode.getChildren()) {
            treeNode.add(buildSwingNode(child));
        }
        return treeNode;
    }

    private Set<String> snapshotExpandedTreePaths(File selectedDirectory) {
        Set<String> paths = new LinkedHashSet<String>();
        if (projectRoot == null || fileTree == null || fileTree.getModel() == null) {
            return paths;
        }
        try {
            if (!projectRoot.getCanonicalFile().equals(selectedDirectory.getCanonicalFile())) {
                return paths;
            }
        } catch (IOException ignored) {
            return paths;
        }
        Object rootObject = fileTree.getModel().getRoot();
        if (!(rootObject instanceof DefaultMutableTreeNode)) {
            return paths;
        }
        TreePath rootPath = new TreePath(((DefaultMutableTreeNode) rootObject).getPath());
        Enumeration<TreePath> expanded = fileTree.getExpandedDescendants(rootPath);
        while (expanded != null && expanded.hasMoreElements()) {
            TreePath path = expanded.nextElement();
            FileNode node = fileNodeFromTreePath(path);
            if (node != null) {
                paths.add(node.getRelativePath());
            }
        }
        return paths;
    }

    private void restoreExpandedPaths(Set<String> expandedPaths) {
        Object rootObject = fileTree.getModel().getRoot();
        if (!(rootObject instanceof DefaultMutableTreeNode)) {
            return;
        }
        DefaultMutableTreeNode root = (DefaultMutableTreeNode) rootObject;
        if (expandedPaths == null || expandedPaths.isEmpty()) {
            fileTree.expandPath(new TreePath(root.getPath()));
            return;
        }
        restoreExpandedPaths(root, expandedPaths);
    }

    private void restoreExpandedPaths(DefaultMutableTreeNode treeNode, Set<String> expandedPaths) {
        FileNode node = fileNodeFromTreeNode(treeNode);
        if (node != null && expandedPaths.contains(node.getRelativePath())) {
            fileTree.expandPath(new TreePath(treeNode.getPath()));
        }
        for (int i = 0; i < treeNode.getChildCount(); i++) {
            restoreExpandedPaths((DefaultMutableTreeNode) treeNode.getChildAt(i), expandedPaths);
        }
    }

    private FileNode fileNodeFromTreePath(TreePath path) {
        if (path == null || !(path.getLastPathComponent() instanceof DefaultMutableTreeNode)) {
            return null;
        }
        return fileNodeFromTreeNode((DefaultMutableTreeNode) path.getLastPathComponent());
    }

    private FileNode fileNodeFromTreeNode(DefaultMutableTreeNode treeNode) {
        if (treeNode == null || !(treeNode.getUserObject() instanceof FileNode)) {
            return null;
        }
        return (FileNode) treeNode.getUserObject();
    }

    private void toggleNode(TreePath path) {
        Object component = path.getLastPathComponent();
        if (!(component instanceof DefaultMutableTreeNode)) {
            return;
        }
        DefaultMutableTreeNode treeNode = (DefaultMutableTreeNode) component;
        Object userObject = treeNode.getUserObject();
        if (!(userObject instanceof FileNode)) {
            return;
        }
        FileNode fileNode = (FileNode) userObject;
        boolean selected = !fileNode.isSelected();
        setNodeSelected(treeNode, selected);
        updateParentSelection(treeNode);
        treeModel.nodeChanged(treeNode);
        fileTree.repaint();
        setStatus("已选择文件：" + collectSelectedFileNodes().size());
    }

    private void setNodeSelected(DefaultMutableTreeNode treeNode, boolean selected) {
        Object userObject = treeNode.getUserObject();
        if (userObject instanceof FileNode) {
            FileNode fileNode = (FileNode) userObject;
            fileNode.setSelected(!fileNode.isDirectory() || hasSelectableChild(treeNode) ? selected : false);
        }
        for (int i = 0; i < treeNode.getChildCount(); i++) {
            setNodeSelected((DefaultMutableTreeNode) treeNode.getChildAt(i), selected);
        }
    }

    private boolean hasSelectableChild(DefaultMutableTreeNode treeNode) {
        if (treeNode.getChildCount() == 0) {
            Object userObject = treeNode.getUserObject();
            return userObject instanceof FileNode && !((FileNode) userObject).isDirectory();
        }
        for (int i = 0; i < treeNode.getChildCount(); i++) {
            if (hasSelectableChild((DefaultMutableTreeNode) treeNode.getChildAt(i))) {
                return true;
            }
        }
        return false;
    }

    private void updateParentSelection(DefaultMutableTreeNode treeNode) {
        DefaultMutableTreeNode parent = (DefaultMutableTreeNode) treeNode.getParent();
        while (parent != null) {
            boolean anySelected = false;
            for (int i = 0; i < parent.getChildCount(); i++) {
                DefaultMutableTreeNode child = (DefaultMutableTreeNode) parent.getChildAt(i);
                Object userObject = child.getUserObject();
                if (userObject instanceof FileNode && ((FileNode) userObject).isSelected()) {
                    anySelected = true;
                    break;
                }
            }
            Object parentObject = parent.getUserObject();
            if (parentObject instanceof FileNode) {
                ((FileNode) parentObject).setSelected(anySelected);
                treeModel.nodeChanged(parent);
            }
            parent = (DefaultMutableTreeNode) parent.getParent();
        }
    }

    private List<FileNode> collectSelectedFileNodes() {
        List<FileNode> result = new ArrayList<FileNode>();
        Object root = fileTree.getModel().getRoot();
        if (root instanceof DefaultMutableTreeNode) {
            collectSelectedFileNodes((DefaultMutableTreeNode) root, result);
        }
        return result;
    }

    private void collectSelectedFileNodes(DefaultMutableTreeNode treeNode, List<FileNode> result) {
        Object userObject = treeNode.getUserObject();
        if (userObject instanceof FileNode) {
            FileNode fileNode = (FileNode) userObject;
            if (!fileNode.isDirectory() && fileNode.isSelected()) {
                result.add(fileNode);
            }
        }
        for (int i = 0; i < treeNode.getChildCount(); i++) {
            collectSelectedFileNodes((DefaultMutableTreeNode) treeNode.getChildAt(i), result);
        }
    }

    private boolean ensureModelConfigured() {
        String problem = com.company.aicoding.ai.ModelConfigurationCheck.problem(config);
        if (problem == null) return true;
        setStatus("请先配置模型，再发送消息");
        if (JOptionPane.showOptionDialog(applicationHost, problem + "\n请先在模型设置中填写服务地址和模型名称。输入的消息已保留。", "需要配置模型",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null,
                new Object[]{"打开模型设置", "暂不发送"}, "打开模型设置") == 0) openSettings();
        return false;
    }

    private void generateChanges() {
        if (currentWorker != null && !currentWorker.isDone()) {
            currentWorker.cancel(true);
            setStatus("对话已中断");
            return;
        }
        if (projectRoot == null) {
            String draft=requirementArea.getText();if(draft.trim().isEmpty()&&codingAttachments.snapshot().isEmpty())return;
            if(codingAttachments.isImporting()){setStatus("附件正在准备，请稍候再发送");return;}
            startConversationIn(null);MainFrame target=visibleWorkspace;
            if(target==null||target.projectRoot==null)return;
            if(target!=this){target.requirementArea.setText(draft);target.codingAttachments.restore(target.codingAttachments.getScope(),codingAttachments.takeForSend());requirementArea.setText("");}
            target.generateChanges();return;
        }
        if (codingAttachments.isImporting()) { setStatus("附件正在准备，请稍候再发送"); return; }
        final String requirement = requirementArea.getText().trim().isEmpty() && !codingAttachments.snapshot().isEmpty()
                ? "请查看本次附件。" : requirementArea.getText().trim();
        if (requirement.length() == 0) {
            JOptionPane.showMessageDialog(applicationHost, "请输入消息。");
            return;
        }
        List<FileNode> selectedNodes = LocalKnowledge.strict()?java.util.Collections.emptyList():collectSelectedFileNodes();
        if (!ensureModelConfigured()) return;
        if (currentConversation == null) {
            try {
                currentConversation = projectStore.createConversation(currentProject.getId(), "新对话", workspaceMode);
                conversationWorkspaces.put(workspaceKey(), this);
                List<File> staged = codingAttachments.takeForSend();
                codingAttachments.setScope(workspaceKey());
                codingAttachments.restore(workspaceKey(), staged);
            } catch (IOException ex) {
                showError("无法保存新对话", ex);
                return;
            }
        }
        requirementArea.setText("");
        if(LocalKnowledge.strict())generateKnowledgeAnswer(requirement);else generateAuto(requirement, selectedNodes);
    }

    private void generateKnowledgeAnswer(final String question){
        ((ConversationTextPane) conversationArea).followNewMessages();
        appendConversationMessage("user",question,new ArrayList<String>(),new ArrayList<String>(),false);
        final ConversationMessage answer=appendConversationMessage("assistant","正在检索知识库…",new ArrayList<String>(),new ArrayList<String>(),true);
        answer.setTaskStatus("running");answer.setThinkingRequested(config.isThinkingEnabled());answer.setThinkingRunning(config.isThinkingEnabled());
        final AppConfig requestConfig=config;setBusy(true,"仅知识库问答：正在检索本地资料");
        SwingWorker<String,String> worker=new SwingWorker<String,String>(){
            KnowledgeIndex.Result found;final StringBuilder streamed=new StringBuilder();
            protected String doInBackground()throws Exception{
                found=KnowledgeIndex.search(KnowledgeLibrary.home(),question,true);
                if(found.citations.isEmpty())return found.status+"。";
                OpenAiCompatibleClient client=contextClient(requestConfig, false);
                client.setReasoningListener(delta->SwingUtilities.invokeLater(()->{if(!isDone()){answer.setThinkingContent(answer.getThinkingContent()+delta);updateConversationArea();}}));
                return client.knowledgeChatStream(question,found.context,delta->publish(delta));
            }
            protected void process(List<String> values){for(String value:values)streamed.append(value);answer.setContent(streamed.toString());updateConversationArea();}
            protected void done(){try{String text=get();List<KnowledgeLibrary.Citation> used=KnowledgeAnswers.citations(text,found==null?java.util.Collections.emptyList():found.citations);answer.setKnowledgeCitations(used);answer.setContent(text);answer.setTaskStatus("completed");answer.setTaskAction("仅依据本次知识库检索片段回答");setStatus(found==null?"知识库问答完成":found.status);}catch(Exception ex){answer.setContent(isCancelled()?"知识库问答已中断。":"知识库问答失败："+unwrap(ex).getMessage());answer.setTaskStatus(isCancelled()?"cancelled":"failed");if(!isCancelled())setStatus("知识库问答失败，请查看问题提示");}finally{answer.setThinkingRunning(false);saveConversationState();updateConversationArea();setBusy(false,null);currentWorker=null;}}
        };currentWorker=worker;worker.execute();
    }

    private void generateModify(final String requirement, final List<FileNode> selectedNodes,
                                final String conversationContext) {
        if (selectedNodes.isEmpty()) {
            JOptionPane.showMessageDialog(applicationHost, "请至少勾选一个代码文件。");
            return;
        }

        ((ConversationTextPane) conversationArea).followNewMessages();
        appendConversationMessage("user", requirement, selectedNodePathList(selectedNodes), new ArrayList<String>(), false);
        final ConversationMessage resultMessage = appendConversationMessage("assistant", "修改模式正在读取文件...",
                new ArrayList<String>(), new ArrayList<String>(), false);
        setBusy(true, "正在读取文件并调用模型...");
        resetLiveOutput("修改模式实时状态");
        clearAiResult();
        auditLogger.log("ai_request_start", "model=" + config.getModel() + " baseUrl=" + config.getApiBaseUrl()
                + " selectedCount=" + selectedNodes.size() + " paths=" + selectedNodePaths(selectedNodes)
                + " requirementLength=" + requirement.length());

        SwingWorker<AiChangeResponse, String> worker = new SwingWorker<AiChangeResponse, String>() {
            private List<SelectedFile> selectedFiles;
            private final List<String> steps = new ArrayList<String>();
            private final List<AgentTraceStep> trace = new ArrayList<AgentTraceStep>();
            private final AgentTraceStep modelStreamTrace = new AgentTraceStep(
                    0, "modelStream", config.getModel(), "等待结构化输出");
            private int streamedChars;
            private int lastStructuredProgressChars;

            @Override
            protected AiChangeResponse doInBackground() throws Exception {
                FileContextReader contextReader = new FileContextReader(projectRoot, config.getMaxFileBytes(), config.getMaxTotalBytes());
                selectedFiles = contextReader.readSelectedFiles(selectedNodes);
                steps.add("读取上下文文件：" + selectedFilePathList(selectedFiles));
                trace.add(new AgentTraceStep(0, "selectedContext", selectedFilePathList(selectedFiles).toString(),
                        "已读取修改上下文"));
                trace.add(modelStreamTrace);
                OpenAiCompatibleClient client = contextClient(config, false);
                client.setWorkspaceMode(workspaceMode);
                return generateAndValidateChanges(client, requirement, selectedFiles, conversationContext,
                        steps, trace, new OpenAiCompatibleClient.StreamListener() {
                            @Override
                            public void onDelta(String delta) {
                                streamedChars += delta == null ? 0 : delta.length();
                                modelStreamTrace.setResultSummary("已接收 " + streamedChars + " 字符");
                                if (streamedChars - lastStructuredProgressChars >= 1024) {
                                    lastStructuredProgressChars = streamedChars;
                                    publish("修改模式正在生成修改预览，已接收 " + streamedChars + " 字符...");
                                }
                            }

                            @Override
                            public void onStructuredRetry() {
                                publish("模型结构化输出不完整，正在自动重新生成...");
                            }
                        });
            }

            @Override
            protected void process(List<String> chunks) {
                String progress = "修改模式正在生成修改预览...";
                for (String chunk : chunks) {
                    progress = chunk;
                }
                appendLiveOutput(progress + "\n");
                if (resultMessage != null) {
                    resultMessage.setContent(progress);
                    resultMessage.setAgentSteps(steps);
                    resultMessage.setAgentTrace(trace);
                    updateConversationArea();
                }
            }

            @Override
            protected void done() {
                try {
                    lastSelectedFiles = selectedFiles == null ? new ArrayList<SelectedFile>() : selectedFiles;
                    AiChangeResponse response = get();
                    showResponse(response);
                    auditLogger.log("ai_response", "changes=" + response.getChanges().size()
                            + " paths=" + changePaths(response.getChanges()));
                    trace.add(new AgentTraceStep(0, "validateChanges", changePathList(response.getChanges()).toString(),
                            "结构化结果已解析并通过路径校验"));
                    modelStreamTrace.setResultSummary("流式接收完成，共 " + streamedChars + " 字符");
                    resultMessage.setContent(response.getSummary() == null ? "模型已返回修改结果。" : response.getSummary());
                    resultMessage.setChangedPaths(changePathList(response.getChanges()));
                    resultMessage.setAgentSteps(steps);
                    resultMessage.setAgentTrace(trace);
                    saveConversationState();
                    updateConversationArea();
                    setStatus("模型返回完成");
                } catch (Exception ex) {
                    if (isCancelled()) {
                        resultMessage.setContent("修改模式已中断。");
                        setStatus("生成已中断");
                    } else {
                        resultMessage.setContent("修改模式失败：" + oneLine(unwrap(ex).getMessage(), 500));
                        showError("生成修改失败", unwrap(ex));
                    }
                    resultMessage.setAgentSteps(steps);
                    resultMessage.setAgentTrace(trace);
                    saveConversationState();
                    updateConversationArea();
                } finally {
                    setBusy(false, null);
                    currentWorker = null;
                }
            }
        };
        currentWorker = worker;
        worker.execute();
    }

    private void generateChat(final String message) {
        if (!ensureModelConfigured()) return;
        final List<FileNode> selectedNodes = collectSelectedFileNodes();
        final String conversationContext = buildConversationContext();
        ((ConversationTextPane) conversationArea).followNewMessages();
        appendConversationMessage("user", message, selectedNodePathList(selectedNodes), new ArrayList<String>(), false);
        final ConversationMessage streamingMessage = appendConversationMessage("assistant", "", new ArrayList<String>(),
                new ArrayList<String>(), true);
        final AgentTraceStep streamTrace = new AgentTraceStep(0, "modelStream", config.getModel(), "等待首个输出片段");
        streamingMessage.setAgentTrace(new ArrayList<AgentTraceStep>(java.util.Arrays.asList(streamTrace)));
        clearAiResult();
        resetLiveOutput("聊天模式实时输出");
        setBusy(true, "正在请求模型回复...");
        SwingWorker<String, String> worker = new SwingWorker<String, String>() {
            private final StringBuilder streamedAnswer = new StringBuilder();
            private String requestMetrics = "";

            @Override
            protected String doInBackground() throws Exception {
                List<SelectedFile> selectedFiles = new ArrayList<SelectedFile>();
                if (!selectedNodes.isEmpty()) {
                    FileContextReader contextReader = new FileContextReader(projectRoot,
                            config.getMaxFileBytes(), config.getMaxTotalBytes());
                    selectedFiles = contextReader.readSelectedFiles(selectedNodes);
                }
                requestMetrics = modelRequestMetrics(message, selectedFiles, conversationContext);
                return contextClient(config, false).chatStream(message, selectedFiles, conversationContext,
                        new OpenAiCompatibleClient.StreamListener() {
                            @Override
                            public void onDelta(String delta) {
                                publish(delta);
                            }
                        });
            }

            @Override
            protected void process(List<String> chunks) {
                for (String chunk : chunks) {
                    streamedAnswer.append(chunk);
                    appendLiveOutput(chunk);
                }
                streamingMessage.setContent(streamedAnswer.toString());
                streamTrace.setResultSummary("已接收 " + streamedAnswer.length() + " 字符");
                updateConversationArea();
            }

            @Override
            protected void done() {
                try {
                    String answer = get();
                    streamingMessage.setContent(answer);
                    streamTrace.setResultSummary("流式回复完成，共 " + answer.length() + " 字符；" + requestMetrics);
                    saveConversationState();
                    updateConversationArea();
                    setStatus("聊天回复完成");
                } catch (Exception ex) {
                    if (isCancelled()) {
                        setStatus("对话已中断");
                    } else {
                        streamingMessage.setContent("聊天失败：" + unwrap(ex).getMessage());
                        saveConversationState();
                        updateConversationArea();
                        showError("聊天失败", unwrap(ex));
                    }
                } finally {
                    setBusy(false, null);
                    currentWorker = null;
                }
            }
        };
        currentWorker = worker;
        worker.execute();
    }

    private void sendDatabaseQuery() {
        if (currentWorker != null && !currentWorker.isDone()) {
            currentWorker.cancel(true);
            setStatus("数据库操作已中断");
            return;
        }
        if (databaseRequirementArea == null) {
            return;
        }
        if (databaseAttachments.isImporting()) { setStatus("附件正在准备，请稍候再发送"); return; }
        final String question = databaseRequirementArea.getText().trim().isEmpty() && !databaseAttachments.snapshot().isEmpty()
                ? "请查看本次附件。" : databaseRequirementArea.getText().trim();
        if (question.length() == 0) {
            JOptionPane.showMessageDialog(applicationHost, "请输入数据库指令。");
            return;
        }
        if (!ensureModelConfigured()) return;
        databaseRequirementArea.setText("");
        generateDatabase(question);
    }

    private void generateDatabase(final String question) {
        final String attachmentScope = databaseAttachments.getScope();
        final List<File> messageFiles = databaseAttachments.takeForSend();
        final AppConfig requestConfig = config;
        databaseSessionState.beginUserGoal(question);
        final String conversationContext = buildDatabaseConversationContext();
        ((ConversationTextPane) databaseConversationArea).followNewMessages();
        appendDatabaseConversationMessage("user", question, MessageAttachmentTray.names(messageFiles),
                new ArrayList<String>(), false);
        final ConversationMessage resultMessage = appendDatabaseConversationMessage("assistant",
                "",
                new ArrayList<String>(), new ArrayList<String>(), false, new ArrayList<String>(),
                new ArrayList<AgentTraceStep>());
        resultMessage.setThinkingRequested(requestConfig.isThinkingEnabled());
        resultMessage.setThinkingRunning(true);
        setBusy(true, "正在读取数据库结构并生成操作方案...");
        auditLogger.log("database_operation_start", "project=" + (currentProject == null ? "" : currentProject.getPath())
                + " questionLength=" + question.length());

        SwingWorker<String, String> worker = new SwingWorker<String, String>() {
            private final StringBuilder thoughts = new StringBuilder();
            private volatile String lastDisplayedProgress="准备数据库请求";
            private final long startedAt = System.currentTimeMillis();
            private volatile String answerPreview = "";
            private volatile int receivedChars;
            private final List<String> steps = new ArrayList<String>();
            private final List<AgentTraceStep> trace = new ArrayList<AgentTraceStep>();
            private DatabaseOperation plannedWrite;
            private int estimatedWriteRows = -1;
            private DatabaseAgentRuntime.Result loopResult;

            @Override
            protected String doInBackground() throws Exception {
                boolean useLoopDatabaseAgent = true;
                if (useLoopDatabaseAgent) {
                    File artifactDirectory = new File(AppConfig.DEFAULT_FILE.getParentFile(), "database-artifacts");
                    OpenAiCompatibleClient databaseClient = contextClient(requestConfig, true);
                    databaseClient.setResponsePreviewListener((text, chars) -> {
                        if (isCancelled()) return;
                        answerPreview = text; receivedChars = chars;
                        publish(RESPONSE_PREVIEW_EVENT);
                    });
                    databaseClient.setReasoningListener(delta -> {
                        if (isCancelled()) return;
                        synchronized(thoughts) { thoughts.append(delta); }
                        publish(delta);
                    });
                    databaseClient.setContextProgressListener(message -> SwingUtilities.invokeLater(() -> setStatus(message)));
                    databaseClient.setMessageAttachments(MessageAttachmentTray.read(messageFiles, config.getMaxFileBytes(), config.getMaxTotalBytes()));
                    loopResult = new DatabaseAgentRuntime(config, databaseClient,
                            artifactDirectory).run(question, conversationContext,
                            new DatabaseAgentRuntime.Listener() {
                                @Override
                                public void onProgress(final String message) {
                                    lastDisplayedProgress=message;
                                    SwingUtilities.invokeLater(new Runnable() {
                                        @Override
                                        public void run() {
                                            if (isDone() || isCancelled()) return;
                                            resultMessage.setTaskAction("已用时 " + (System.currentTimeMillis() - startedAt) / 1000
                                                    + " 秒 · " + lastDisplayedProgress);
                                            if (databaseLiveOutputArea != null) {
                                                databaseLiveOutputArea.setText("进行中\n\n" + message);
                                            }
                                            setStatus(message);
                                            updateDatabaseConversationArea();
                                        }
                                    });
                                }
                            });
                    steps.addAll(loopResult.getSteps());
                    trace.addAll(loopResult.getTrace());
                    plannedWrite = loopResult.getPlannedWrite();
                    estimatedWriteRows = loopResult.getEstimatedRows();
                    return loopResult.getAnswer();
                }
                DatabaseQueryService database = new DatabaseQueryService(config);
                OpenAiCompatibleClient aiClient = contextClient(config, true);
                String connectionInfo = database.testConnection();
                steps.add("实测数据库连接成功：" + connectionInfo);
                trace.add(new AgentTraceStep(0, "databaseConnection", "connected", connectionInfo));
                DatabaseCatalog catalog = database.readCatalog();
                steps.add("本地读取轻量表名索引：" + catalog.getTableCount() + " 张表/视图");
                trace.add(new AgentTraceStep(0, "databaseCatalogLocal", "仅保留在本地",
                        catalog.getTableCount() + " 个名称；未读取字段和数据"));
                int tableIndexBudget = Math.min(20000, Math.max(4000, config.getMaxContextChars() / 2));
                String modelTableIndex = catalog.toModelIndex(tableIndexBudget);
                DatabaseSqlPlan route = aiClient.planDatabaseRequest(question, modelTableIndex,
                        conversationContext, connectionInfo);
                String routedAction = route == null ? "" : route.getAction();
                if (DatabaseSqlPlan.ACTION_FIND_TABLES.equals(routedAction)
                        && isDatabaseSchemaOverviewQuestion(question)) {
                    routedAction = DatabaseSqlPlan.ACTION_DESCRIBE_SCHEMA;
                    trace.add(new AgentTraceStep(1, "databaseRouteCorrected", "查找相关表 → 库概览",
                            "用户询问全库表及业务概况，不应要求补充关键词"));
                }
                if (DatabaseSqlPlan.ACTION_DESCRIBE_SCHEMA.equals(routedAction)
                        && isDatabaseTableSearchQuestion(question)) {
                    routedAction = DatabaseSqlPlan.ACTION_FIND_TABLES;
                    trace.add(new AgentTraceStep(1, "databaseRouteCorrected", "结构概览 → 查找相关表",
                            "问题是在寻找某类表，避免输出全库目录"));
                }
                trace.add(new AgentTraceStep(0, "databaseModelInput", "发给模型：问题、连接信息、精简表名索引",
                        "未发送全部字段、连接密码、内部日志或数据库数据"));
                if (DatabaseSqlPlan.ACTION_REPLY.equals(routedAction)) {
                    String response = route.getResponse();
                    if (response == null || response.trim().length() == 0) {
                        response = route.getReason();
                    }
                    steps.add("模型判断本次无需执行 SQL");
                    trace.add(new AgentTraceStep(1, "databaseReply", "未读取字段", "直接回答用户"));
                    return response == null || response.trim().length() == 0
                            ? "请告诉我需要查询或操作哪些数据库内容。" : response.trim();
                }
                if (DatabaseSqlPlan.ACTION_TEST_CONNECTION.equals(routedAction)) {
                    steps.add("模型判断为连接状态检查，未读取表字段、未生成 SQL");
                    trace.add(new AgentTraceStep(1, "databaseConnectionTest", "connected", connectionInfo));
                    return "数据库连接正常。当前连接到：" + connectionInfo + "。";
                }
                if (DatabaseSqlPlan.ACTION_DESCRIBE_SCHEMA.equals(routedAction)) {
                    steps.add("模型判断为结构概况请求，直接使用本地实时表名索引");
                    trace.add(new AgentTraceStep(1, "databaseMetadata", "本地元数据",
                            catalog.getTableCount() + " 张表/视图"));
                    return describeDatabaseCatalog(catalog);
                }

                List<String> selectedTables = route == null ? new ArrayList<String>()
                        : catalog.validateSelectedTables(route.getTables(), 20);
                if (DatabaseSqlPlan.ACTION_FIND_TABLES.equals(routedAction)) {
                    LinkedHashSet<String> candidateSet = new LinkedHashSet<String>(selectedTables);
                    for (String localCandidate : catalog.findLikelyTables(question, 12)) {
                        candidateSet.add(localCandidate);
                        if (candidateSet.size() >= 12) {
                            break;
                        }
                    }
                    selectedTables = new ArrayList<String>(candidateSet);
                    DatabaseSchema candidates = database.readSchema(catalog, selectedTables);
                    steps.add("按业务含义查找候选表：" + candidates.getTableCount() + " 张");
                    trace.add(new AgentTraceStep(1, "databaseTableSearch", selectedTables.toString(),
                            "仅读取候选表字段，不列出全库目录"));
                    return describeDatabaseTableCandidates(question, candidates);
                }
                DatabaseSchema schema = database.readSchema(catalog, selectedTables);
                steps.add("按需读取字段：" + schema.getTableCount() + " 张候选表");
                trace.add(new AgentTraceStep(0, "databaseColumnsLocal", selectedTables.toString(),
                        "仅这些表的字段会用于 SQL 生成"));
                String schemaPrompt = schema.toPromptTextForQuestion(question);

                DatabaseQueryResult result = null;
                String safeSql = null;
                String retryContext = conversationContext;
                IOException lastQueryError = null;
                for (int attempt = 1; attempt <= 2; attempt++) {
                    DatabaseSqlPlan plan = aiClient.generateDatabaseSql(question, schemaPrompt, retryContext,
                            connectionInfo);
                    String action = plan == null ? "" : plan.getAction();
                    if (DatabaseSqlPlan.ACTION_REPLY.equals(action)) {
                        String response = plan.getResponse();
                        if (response == null || response.trim().length() == 0) {
                            response = plan.getReason();
                        }
                        if (response == null || response.trim().length() == 0) {
                            response = "请告诉我需要查询或操作哪些数据库内容。";
                        }
                        steps.add("模型判断本次无需执行 SQL");
                        trace.add(new AgentTraceStep(attempt, "databaseReply", "no sql", "直接回答用户"));
                        return response.trim();
                    }
                    if (DatabaseSqlPlan.ACTION_TEST_CONNECTION.equals(action)) {
                        steps.add("模型判断为连接状态检查，未生成 SQL");
                        trace.add(new AgentTraceStep(attempt, "databaseConnectionTest", "connected",
                                connectionInfo));
                        return "数据库连接正常。当前连接到：" + connectionInfo + "。";
                    }
                    if (DatabaseSqlPlan.ACTION_DESCRIBE_SCHEMA.equals(action)) {
                        steps.add("模型判断为结构信息请求，直接使用实时元数据");
                        trace.add(new AgentTraceStep(attempt, "databaseMetadata", "live metadata",
                                schema.getTableCount() + " 张表"));
                        return describeDatabaseSchema(schema);
                    }
                    if (!DatabaseSqlPlan.ACTION_SQL.equals(action)) {
                        lastQueryError = new IOException("模型返回了未知数据库动作：" + action);
                    } else if (plan.getSql() == null || plan.getSql().trim().length() == 0) {
                        String reason = plan == null ? "模型没有返回查询计划。" : plan.getReason();
                        if (reason == null || reason.trim().length() == 0) {
                            reason = "当前数据库结构无法回答这个问题。";
                        }
                        lastQueryError = new IOException(reason);
                    } else {
                        try {
                            DatabaseOperation operation = SqlSafetyValidator.validateOperation(plan.getSql());
                            safeSql = operation.getSql();
                            if (operation.requiresConfirmation()) {
                                plannedWrite = operation;
                                estimatedWriteRows = database.estimateAffectedRows(operation);
                                steps.add("第 " + attempt + " 轮通过 " + operation.getType().getDisplayName()
                                        + " SQL 安全校验，等待用户确认");
                                trace.add(new AgentTraceStep(attempt, "databaseValidate",
                                        operation.getType().name(), "通过本地 SQL 安全校验，尚未执行"));
                                break;
                            }
                            steps.add("第 " + attempt + " 轮通过只读 SQL 校验");
                            trace.add(new AgentTraceStep(attempt, "databaseValidate", "SELECT/WITH",
                                    "通过只读安全校验"));
                            result = database.executeReadOnly(safeSql);
                            break;
                        } catch (SQLException ex) {
                            lastQueryError = new IOException("数据库执行 SQL 失败：" + ex.getMessage(), ex);
                            trace.add(new AgentTraceStep(attempt, "databaseSqlFailed", plan.getSql(),
                                    ex.getMessage() == null ? ex.toString() : ex.getMessage()));
                            errorLogger.log("数据库 SQL 执行失败", lastQueryError);
                        } catch (IllegalArgumentException ex) {
                            lastQueryError = new IOException("SQL 安全校验失败：" + ex.getMessage(), ex);
                            trace.add(new AgentTraceStep(attempt, "databaseSqlRejected", plan.getSql(),
                                    ex.getMessage() == null ? ex.toString() : ex.getMessage()));
                            errorLogger.log("数据库 SQL 安全校验失败", lastQueryError);
                        }
                    }
                    if (attempt < 2) {
                        steps.add("第 " + attempt + " 轮查询未成功，带错误原因自动重试");
                        trace.add(new AgentTraceStep(attempt, "databaseQueryRetry", "query error",
                                "重新生成查询"));
                        retryContext = appendDatabaseQueryRetryContext(retryContext,
                                lastQueryError == null ? "未生成有效 SQL" : lastQueryError.getMessage());
                    }
                }
                if (plannedWrite != null) {
                    trace.add(new AgentTraceStep(0, "databaseSql", "未执行", plannedWrite.getSql()));
                    trace.add(new AgentTraceStep(0, "databaseWritePreview", String.valueOf(estimatedWriteRows),
                            "已生成操作方案，等待用户手动确认"));
                    return "";
                }
                if (result == null || safeSql == null) {
                    String reason = lastQueryError == null ? "没有可靠的查询条件。" : lastQueryError.getMessage();
                    steps.add("未执行 SQL：" + reason);
                    trace.add(new AgentTraceStep(0, "databaseFinish", "", "未找到可靠查询路径"));
                    if (lastQueryError != null) {
                        errorLogger.log("数据库查询未能生成可执行方案", lastQueryError);
                    }
                    return "数据库没有执行查询。\n原因：" + reason
                            + "\n\n为避免杜撰，本次不会根据猜测给出答案。";
                }
                trace.add(new AgentTraceStep(0, "databaseSql", "", safeSql));
                trace.add(new AgentTraceStep(0, "databaseResult", "", result.toDisplayText()));
                steps.add("实时执行查询：返回 " + result.getRowCount() + " 行");
                trace.add(new AgentTraceStep(0, "databaseQuery", "read-only", "返回 " + result.getRowCount() + " 行"));

                String directAnswer;
                if (result.getRowCount() == 0) {
                    directAnswer = "数据库中没有找到符合条件的记录，不能据此推断具体数值。";
                    steps.add("没有匹配记录，未进行推测性回答");
                    trace.add(new AgentTraceStep(0, "databaseAnswer", "no rows", "没有匹配记录"));
                } else {
                    directAnswer = summarizeDatabaseResultWithLoop(aiClient, question, safeSql,
                            databaseResultForModel(result.toDisplayText()), conversationContext, steps, trace);
                }

                return directAnswer;
            }

            @Override
            protected void process(List<String> chunks) {
                synchronized(thoughts) { resultMessage.setThinkingContent(thoughts.toString()); }
                if (!isDone() && !isCancelled()) {
                    for (String chunk : chunks) if (chunk.startsWith(RESPONSE_PREVIEW_EVENT)) resultMessage.setContent(answerPreview);
                    String status = "已用时 " + (System.currentTimeMillis() - startedAt) / 1000
                            + " 秒 · " + lastDisplayedProgress;
                    resultMessage.setTaskStatus("running"); resultMessage.setTaskAction(status); setStatus(status);
                }
                updateDatabaseConversationArea();
            }

            @Override
            protected void done() {
                boolean handedOffWrite = false;
                synchronized(thoughts) { resultMessage.setThinkingContent(thoughts.toString()); }
                resultMessage.setThinkingRunning(false);
                try {
                    String answer = get();
                    databaseAttachments.consume(messageFiles);
                    if (loopResult != null) {
                        databaseLastSql = loopResult.getLastSql();
                        databaseLastRawResult = loopResult.getLastRawResult();
                        databaseArtifacts = loopResult.getArtifacts();
                        updateDatabasePreviewAreas();
                        if (!databaseArtifacts.isEmpty() && answer != null) {
                            StringBuilder withFiles = new StringBuilder(answer.trim());
                            withFiles.append("\n\n已准备导出文件：");
                            for (File artifact : databaseArtifacts) {
                                withFiles.append("\n• ").append(artifact.getName());
                            }
                            withFiles.append("\n可在“结果与数据预览”下方点击“保存到...”选择目录，"
                                    + "或点击“打开所在目录”。");
                            answer = withFiles.toString();
                        }
                    }
                    if (plannedWrite != null) {
                        confirmAndExecuteDatabaseWrite(question, resultMessage, plannedWrite, estimatedWriteRows,
                                steps, trace);
                        handedOffWrite = true;
                        return;
                    }
                    resultMessage.setContent(answer);
                    if (databaseLiveOutputArea != null) {
                        databaseLiveOutputArea.setText("已完成\n\n" + (answer == null ? "" : answer));
                        databaseLiveOutputArea.setCaretPosition(0);
                    }
                    resultMessage.setAgentSteps(steps);
                    resultMessage.setAgentTrace(trace);
                    databaseSessionState.recordTrace(trace);
                    databaseSessionState.recordAssistantConclusion(answer);
                    saveDatabaseConversationState();
                    updateDatabaseConversationArea();
                    auditLogger.log("database_query_success", "rows=" + lastStepRowCount(steps));
                    setStatus("数据库查询完成");
                } catch (Exception ex) {
                    databaseAttachments.restore(attachmentScope, messageFiles);
                    Throwable cause = unwrap(ex);
                    String hint = com.company.aicoding.ai.ModelConfigurationCheck.failureHint(cause);
                    String error = "数据库查询失败：" + (hint != null ? hint + " 可通过设置检查模型配置。" : (cause.getMessage() == null ? cause.toString() : cause.getMessage()));
                    resultMessage.setContent(error);
                    if (databaseLiveOutputArea != null) {
                        databaseLiveOutputArea.setText(error);
                    }
                    resultMessage.setAgentSteps(steps);
                    resultMessage.setAgentTrace(trace);
                    databaseSessionState.recordTrace(trace);
                    databaseSessionState.recordAssistantConclusion(error);
                    saveDatabaseConversationState();
                    updateDatabaseConversationArea();
                    auditLogger.log("database_query_failed", "type=" + cause.getClass().getName());
                    if (!isCancelled()) showError("数据库查询失败", cause);
                } finally {
                    if (!handedOffWrite) {
                        setBusy(false, null);
                        currentWorker = null;
                    }
                }
            }
        };
        currentWorker = worker;
        worker.execute();
        startResponseClock(worker, resultMessage, true);
    }

    private void startResponseClock(final SwingWorker<?,?> worker, final ConversationMessage message, final boolean database) {
        final long started = System.currentTimeMillis();
        javax.swing.Timer timer = new javax.swing.Timer(1000, event -> {
            if (worker.isDone() || worker.isCancelled()) { ((javax.swing.Timer)event.getSource()).stop(); return; }
            String elapsed = "已用时 " + (System.currentTimeMillis() - started) / 1000 + " 秒";
            String action = message.getTaskAction();
            message.setTaskStatus("running");
            message.setTaskAction(action.startsWith("已用时 ") ? action.replaceFirst("已用时 \\d+ 秒", elapsed)
                    : elapsed + " · " + action);
            if (database) updateDatabaseConversationArea(); else updateConversationArea();
        });
        timer.start();
    }

    private String databaseOperationImpactText(DatabaseOperation operation, int estimatedRows) {
        if (estimatedRows >= 0) {
            return "预计影响：" + estimatedRows + " 行（执行时数据可能已变化）";
        }
        if (operation == null) {
            return "预计影响：以数据库实际执行结果为准";
        }
        switch (operation.getType()) {
            case CREATE:
                return "预计影响：创建新的数据库对象";
            case ALTER:
                return "预计影响：修改现有表结构，请确认应用程序兼容性";
            case DROP:
                return "危险操作：将删除数据库对象及其中的数据，通常不可恢复";
            case TRUNCATE:
                return "危险操作：将清空目标表中的全部数据，通常不可恢复";
            case INSERT:
                return "预计影响：新增记录，实际数量以数据库执行结果为准";
            default:
                return "预计影响：以数据库实际执行结果为准";
        }
    }

    private void confirmAndExecuteDatabaseWrite(final String question, final ConversationMessage resultMessage,
                                                final DatabaseOperation operation, final int estimatedRows,
                                                final List<String> steps, final List<AgentTraceStep> trace) {
        if (!config.isDatabaseEnabled()) {
            resultMessage.setContent("当前数据库连接处于仅查询模式，未执行“"
                    + operation.getType().getDisplayName() + "”操作。请在数据库连接设置的更多选项中勾选“允许数据修改”。");
            steps.add("数据库连接处于仅查询模式，未执行写入操作");
            trace.add(new AgentTraceStep(0, "databaseWriteBlocked", operation.getType().name(), "仅查询模式"));
            resultMessage.setAgentSteps(steps);
            resultMessage.setAgentTrace(trace);
            saveDatabaseConversationState();
            updateDatabaseConversationArea();
            setStatus("数据库当前仅允许查询");
            setBusy(false, null);
            currentWorker = null;
            return;
        }
        String affectedText = databaseOperationImpactText(operation, estimatedRows);
        String message = "将要执行“" + operation.getType().getDisplayName() + "”操作。\n\n"
                + affectedText + "\n\nSQL：\n" + operation.getSql()
                + "\n\n请核对以上内容。确认后才会连接数据库执行。";
        boolean confirmed = OperationConfirmDialog.show(applicationHost,
                "确认数据库" + operation.getType().getDisplayName() + "操作", message, JOptionPane.WARNING_MESSAGE);
        if (!confirmed) {
            resultMessage.setContent("已取消数据库" + operation.getType().getDisplayName() + "操作，未修改任何数据。");
            steps.add("用户取消了数据库" + operation.getType().getDisplayName() + "操作");
            trace.add(new AgentTraceStep(0, "databaseWriteCancelled", operation.getType().name(), "用户未确认"));
            resultMessage.setAgentSteps(steps);
            resultMessage.setAgentTrace(trace);
            saveDatabaseConversationState();
            updateDatabaseConversationArea();
            auditLogger.log("database_operation_cancelled", "type=" + operation.getType().name());
            setStatus("已取消数据库操作");
            setBusy(false, null);
            currentWorker = null;
            return;
        }
        if (operation.requiresTypedConfirmation()) {
            String confirmationText = operation.getTypedConfirmationText();
            String typed = OperationConfirmDialog.requestText(applicationHost, "危险操作二次确认",
                    operation.getType().getDisplayName() + "操作可能不可恢复。请再次核对 SQL 后，输入“"
                            + confirmationText + "”继续：\n\n" + operation.getSql());
            if (!confirmationText.equals(typed == null ? "" : typed.trim())) {
                resultMessage.setContent("已取消" + operation.getType().getDisplayName()
                        + "操作，未修改数据库。必须手动输入“" + confirmationText + "”才会执行。");
                steps.add(operation.getType().getDisplayName() + "二次确认未通过，未执行 SQL");
                trace.add(new AgentTraceStep(0, "databaseDangerousOperationCancelled", "typed confirmation",
                        "用户未输入" + confirmationText));
                resultMessage.setAgentSteps(steps);
                resultMessage.setAgentTrace(trace);
                saveDatabaseConversationState();
                updateDatabaseConversationArea();
                auditLogger.log("database_operation_cancelled", "type=" + operation.getType().name()
                        + " reason=typed_confirmation");
                setStatus("已取消危险数据库操作");
                setBusy(false, null);
                currentWorker = null;
                return;
            }
        }
        executeConfirmedDatabaseWrite(question, resultMessage, operation, estimatedRows, steps, trace);
    }

    private void executeConfirmedDatabaseWrite(final String question, final ConversationMessage resultMessage,
                                               final DatabaseOperation operation, final int estimatedRows,
                                               final List<String> steps, final List<AgentTraceStep> trace) {
        setBusy(true, "正在执行已确认的数据库" + operation.getType().getDisplayName() + "操作...");
        SwingWorker<Integer, Void> worker = new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return new DatabaseQueryService(config).executeWrite(operation);
            }

            @Override
            protected void done() {
                try {
                    int affectedRows = get().intValue();
                    String executionSummary = operation.isDdl()
                            ? "已按你的确认执行数据库" + operation.getType().getDisplayName() + "操作。"
                            : "已按你的确认执行数据库" + operation.getType().getDisplayName()
                                    + "操作。\n实际影响：" + affectedRows + " 行。";
                    resultMessage.setContent(executionSummary);
                    steps.add(operation.isDdl()
                            ? "用户确认后执行 " + operation.getType().getDisplayName() + "操作"
                            : "用户确认后执行 " + operation.getType().getDisplayName() + "：实际影响 "
                                    + affectedRows + " 行"
                                    + (estimatedRows >= 0 ? "（确认前预计 " + estimatedRows + " 行）" : ""));
                    trace.add(new AgentTraceStep(0, "databaseWriteExecuted", String.valueOf(affectedRows),
                            operation.getType().getDisplayName() + "已提交"));
                    resultMessage.setAgentSteps(steps);
                    resultMessage.setAgentTrace(trace);
                    databaseLastSql = operation.getSql();
                    databaseLastRawResult = executionSummary;
                    updateDatabasePreviewAreas();
                    if (operation.isDdl()) {
                        databaseObjectCatalog = null;
                        refreshDatabaseObjectTree("");
                    }
                    saveDatabaseConversationState();
                    updateDatabaseConversationArea();
                    auditLogger.log("database_operation_success", "type=" + operation.getType().name()
                            + " affectedRows=" + affectedRows + " questionLength=" + question.length());
                    setStatus("数据库" + operation.getType().getDisplayName() + "操作完成");
                } catch (Exception ex) {
                    Throwable cause = unwrap(ex);
                    resultMessage.setContent("数据库" + operation.getType().getDisplayName() + "操作失败："
                            + (cause.getMessage() == null ? cause.toString() : cause.getMessage())
                            + "\n\n本次事务已回滚（若数据库驱动支持事务）。");
                    steps.add("数据库" + operation.getType().getDisplayName() + "执行失败，已请求回滚");
                    trace.add(new AgentTraceStep(0, "databaseWriteFailed", operation.getType().name(),
                            cause.getMessage() == null ? cause.toString() : cause.getMessage()));
                    resultMessage.setAgentSteps(steps);
                    resultMessage.setAgentTrace(trace);
                    saveDatabaseConversationState();
                    updateDatabaseConversationArea();
                    auditLogger.log("database_operation_failed", "type=" + operation.getType().name());
                    showError("数据库操作失败", cause);
                } finally {
                    setBusy(false, null);
                    currentWorker = null;
                }
            }
        };
        currentWorker = worker;
        worker.execute();
    }

    private String summarizeDatabaseResultWithLoop(OpenAiCompatibleClient client, String question, String sql,
                                                   String rawResult, String conversationContext,
                                                   List<String> steps, List<AgentTraceStep> trace) {
        String retryContext = conversationContext;
        String lastAnswer = "";
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                String answer = client.summarizeDatabaseResult(question, sql, rawResult, retryContext);
                steps.add("生成直观答案：第 " + attempt + " 轮");
                trace.add(new AgentTraceStep(attempt, "databaseAnswer", "summary", "生成直观答案"));
                if (isUsefulDatabaseAnswer(answer)) {
                    return answer;
                }
                lastAnswer = answer == null ? "" : answer;
                steps.add("第 " + attempt + " 轮回答格式不合适，自动重试");
                trace.add(new AgentTraceStep(attempt, "databaseAnswerRetry", "invalid summary", "自动重试"));
                retryContext = appendDatabaseAnswerRetryContext(retryContext, lastAnswer);
            } catch (IOException ex) {
                steps.add("第 " + attempt + " 轮直观回答失败，自动重试");
                trace.add(new AgentTraceStep(attempt, "databaseAnswerRetry", "request failed", "自动重试"));
                retryContext = appendDatabaseAnswerRetryContext(retryContext, ex.getMessage());
            }
        }
        return "数据库已经返回实际数据，但直观摘要生成失败，请查看下面的原始查询结果。";
    }

    private boolean isUsefulDatabaseAnswer(String answer) {
        if (answer == null) {
            return false;
        }
        String value = answer.trim();
        if (value.length() == 0 || value.length() > 1200) {
            return false;
        }
        if (value.startsWith("{") || value.startsWith("[") || value.startsWith("```")
                || value.toLowerCase().contains("select ")) {
            return false;
        }
        return true;
    }

    private String appendDatabaseAnswerRetryContext(String context, String previousAnswer) {
        StringBuilder builder = new StringBuilder();
        if (context != null && context.trim().length() > 0) {
            builder.append(context.trim()).append("\n\n");
        }
        builder.append("上一次直观摘要不符合要求：")
                .append(previousAnswer == null ? "没有返回内容" : oneLine(previousAnswer, 500)).append("\n")
                .append("请重新只根据原始数据库结果，用中文第一句话直接回答用户问题，不要返回 JSON、SQL 或代码块。");
        return builder.toString();
    }

    private String appendDatabaseQueryRetryContext(String context, String error) {
        StringBuilder builder = new StringBuilder();
        if (context != null && context.trim().length() > 0) {
            builder.append(context.trim()).append("\n\n");
        }
        builder.append("上一次数据库操作方案没有通过校验或执行预览：")
                .append(error == null ? "未知查询错误" : oneLine(error, 500)).append("\n")
                .append("请重新判断本次应直接回答、测试连接、描述结构还是生成 SQL。SQL 允许单条 SELECT/WITH、"
                        + "INSERT VALUES、带 WHERE 的 UPDATE/DELETE，以及受确认保护的 CREATE/ALTER/DROP/TRUNCATE。"
                        + "不要猜测不存在的表和字段，也不要生成多条 SQL。 ");
        return builder.toString();
    }

    private String lastStepRowCount(List<String> steps) {
        if (steps == null || steps.isEmpty()) {
            return "unknown";
        }
        String value = steps.get(steps.size() - 1);
        int marker = value.lastIndexOf("：");
        return marker >= 0 ? value.substring(marker + 1).replace(" 行", "") : "unknown";
    }

    private String describeDatabaseSchema(DatabaseSchema schema) {
        if (schema == null || schema.getTableCount() == 0) {
            return "当前账号可见的表数量为 0。数据库可能确实为空，也可能是当前账号没有查看表结构的权限；"
                    + "请检查 Schema 设置和该账号的元数据查看权限。";
        }
        StringBuilder names = new StringBuilder();
        for (DatabaseSchema.TableSchema table : schema.getTables()) {
            if (names.length() > 0) {
                names.append("、");
            }
            names.append(table.getName());
        }
        return "当前账号可见 " + schema.getTableCount() + " 张表：" + names + "。"
                + "如需查看某张表的数据，可以直接告诉我表名和查询条件。";
    }

    private String describeDatabaseCatalog(DatabaseCatalog catalog) {
        if (catalog == null || catalog.getTableCount() == 0) {
            return "当前账号可见的表或视图数量为 0。数据库可能确实为空，也可能是当前账号没有元数据权限；"
                    + "请检查 Schema 设置和账号权限。";
        }
        StringBuilder names = new StringBuilder();
        int shown = 0;
        for (String table : catalog.getTableNames()) {
            if (shown >= 80) {
                break;
            }
            if (names.length() > 0) {
                names.append("、");
            }
            names.append(table);
            shown++;
        }
        String suffix = catalog.isTruncated()
                ? "（该账号可见对象超过 50000 个，为保护客户端仅列出前 50000 个。）"
                : "";
        String listNote = shown < catalog.getTableCount()
                ? "\n（为保证对话可读性，仅展示前 " + shown + " 个；完整索引仍在本地，可直接按业务含义查找。）" : "";
        return "当前账号可见 " + catalog.getTableCount() + " 张表或视图" + suffix + "。\n\n"
                + summarizeDatabaseCatalogCategories(catalog) + "\n\n表名示例：\n" + names + "。"
                + listNote + "\n\n如需查看某类表或某张表的字段、数据，可以直接告诉我业务含义或表名。";
    }

    private String summarizeDatabaseCatalogCategories(DatabaseCatalog catalog) {
        int workflow = 0;
        int system = 0;
        int office = 0;
        int travel = 0;
        int vehicle = 0;
        int party = 0;
        int other = 0;
        for (String name : catalog.getTableNames()) {
            String value = name == null ? "" : name.toUpperCase(java.util.Locale.ENGLISH);
            if (value.startsWith("ACT_") || value.startsWith("QRTZ_") || value.startsWith("WORKFLOW")
                    || value.contains("PROCESS")) {
                workflow++;
            } else if (value.startsWith("SYS_") || value.contains("_USER") || value.contains("_ROLE")
                    || value.contains("_MENU") || value.contains("_DICT")) {
                system++;
            } else if (value.startsWith("CLPT_") || value.contains("INVOICE") || value.contains("REIMBURSE")) {
                travel++;
            } else if (value.startsWith("CAR_") || value.contains("VEHICLE") || value.contains("DRIVER")) {
                vehicle++;
            } else if (value.startsWith("DJ_")) {
                party++;
            } else if (value.startsWith("DA_") || value.contains("CLOCK") || value.contains("CONFERENCE")) {
                office++;
            } else {
                other++;
            }
        }
        StringBuilder summary = new StringBuilder("按表名判断的模块方向（仅作目录概览，不代表已读取表内数据）：");
        appendCatalogCategory(summary, "流程与任务调度", workflow);
        appendCatalogCategory(summary, "系统账号、角色与权限", system);
        appendCatalogCategory(summary, "办公、人员、考勤与会议", office);
        appendCatalogCategory(summary, "差旅、报销与票据", travel);
        appendCatalogCategory(summary, "车辆与用车", vehicle);
        appendCatalogCategory(summary, "党建/学习", party);
        appendCatalogCategory(summary, "其他业务或历史表", other);
        return summary.toString();
    }

    private void appendCatalogCategory(StringBuilder builder, String name, int count) {
        if (count > 0) {
            builder.append("\n• ").append(name).append("：约 ").append(count).append(" 张");
        }
    }

    private String describeDatabaseTableCandidates(String question, DatabaseSchema schema) {
        if (schema == null || schema.getTableCount() == 0) {
            return "当前表名索引中没有找到与“" + oneLine(question, 80)
                    + "”明确匹配的候选表。你可以补充常用业务词、字段名或系统模块名称，我会继续缩小范围。";
        }
        StringBuilder result = new StringBuilder("找到 ").append(schema.getTableCount())
                .append(" 张可能相关的表（基于实时表名和字段，不代表已经查询过表内数据）：\n");
        for (DatabaseSchema.TableSchema table : schema.getTables()) {
            result.append("• ").append(table.getName());
            if (!table.getColumns().isEmpty()) {
                result.append("：");
                int limit = Math.min(10, table.getColumns().size());
                for (int i = 0; i < limit; i++) {
                    if (i > 0) {
                        result.append("、");
                    }
                    result.append(table.getColumns().get(i).getName());
                }
                if (table.getColumns().size() > limit) {
                    result.append(" 等");
                }
            }
            result.append('\n');
        }
        result.append("\n如果你要查具体人员信息，请告诉我姓名、工号、部门或想看的字段；我会先展示 SQL 再执行查询。");
        return result.toString();
    }

    private boolean isDatabaseTableSearchQuestion(String question) {
        String value = question == null ? "" : question.trim();
        boolean asksForTables = value.contains("表") || value.contains("表格") || value.contains("数据表");
        boolean asksToFind = value.contains("有没有") || value.contains("是否有") || value.contains("哪些")
                || value.contains("哪张") || value.contains("找") || value.contains("存在");
        return asksForTables && asksToFind;
    }

    private boolean isDatabaseSchemaOverviewQuestion(String question) {
        String value = question == null ? "" : question.trim();
        return value.contains("有哪些表") || value.contains("有多少表") || value.contains("多少张表")
                || value.contains("全部表") || value.contains("所有表") || value.contains("表结构概况")
                || (value.contains("表") && (value.contains("大概") || value.contains("概览")
                || value.contains("干嘛") || value.contains("用途")));
    }

    private String databaseResultForModel(String rawResult) {
        String value = rawResult == null ? "" : rawResult;
        int limit = Math.min(16000, Math.max(4000, config.getMaxContextChars() / 2));
        if (value.length() <= limit) {
            return value;
        }
        return value.substring(0, limit)
                + "\n[结果内容较大，客户端仅将前 " + limit + " 个字符发送给模型；完整结果仍显示在本地操作记录中。]";
    }

    private String projectPptTemplatePath="";
    private String projectPptTemplateGuidance(String request,List<FileNode> nodes)throws IOException{
        String source=projectPptTemplatePath;
        if(source.isEmpty()&&request!=null&&(request.contains("模板")||request.contains("参照")||request.contains("参考样式"))){List<String> candidates=new ArrayList<>();for(FileNode node:nodes)if(!node.isDirectory()&&node.getFile().getName().toLowerCase(java.util.Locale.ROOT).matches(".*\\.(pptx|potx)$"))candidates.add(node.getRelativePath());if(candidates.size()==1)source=candidates.get(0);else if(candidates.size()>1)return "用户勾选了多份PPT并提出模板需求，先确认具体参考文件，不擅自选择，也不把全部文件一次读取。";}
        if(source.isEmpty())return "";
        File original=com.company.aicoding.office.OfficeTools.resolve(projectRoot,source);if(!original.isFile())throw new IOException("所选PPT模板不存在，请重新选择："+source);
        String query=new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode().put("source",source).toString();
        return "用户指定项目内PPT参考模板："+source+"。先officeRead分批读取源文件页和对象，再按需officeRenderPages查看页面。实际创建时用officeCreateFromTemplate，query包含"+query+"及需要的slides页序；目标必须是另一个新文件。复用原稿的版式、背景、配图、母版与可编辑元素，增量替换对象，不能只抽取文字后重做一份封面加正文。若用户本次只分析文件则不创建。";
    }

    private void generateAuto(final String requirement, final List<FileNode> selectedNodes) {
        final String extensionContext;
        try{extensionContext=com.company.aicoding.office.OfficeTemplates.guidance("office".equals(workspaceMode)?officeTemplate:"")
                +projectPptTemplateGuidance(requirement,selectedNodes)+new com.company.aicoding.extension.SkillStore().instructions(new java.util.ArrayList<String>(selectedSkills))
                +(mcpEnabled?"\n用户已启用MCP，请按需mcpList发现配置的服务和工具，再mcpCall调用。":"");}
        catch(IOException ex){showError("加载所选Skill失败",ex);return;}
        if(!"office".equals(workspaceMode))com.company.aicoding.account.UsageTracker.record("coding_request");
        final String attachmentScope = codingAttachments.getScope();
        final List<File> messageFiles = codingAttachments.takeForSend();
        final AppConfig requestConfig = config;
        final String conversationContext = buildConversationContext()+"\n"+extensionContext;
        List<String> references = selectedNodePathList(selectedNodes);
        references.addAll(MessageAttachmentTray.names(messageFiles));
        ((ConversationTextPane) conversationArea).followNewMessages();
        appendConversationMessage("user", requirement, references, new ArrayList<String>(), false);
        final ConversationMessage resultMessage = appendConversationMessage("assistant", "",
                new ArrayList<String>(), new ArrayList<String>(), false);
        resultMessage.setTaskStatus("running");
        resultMessage.setThinkingRequested(requestConfig.isThinkingEnabled());
        resultMessage.setThinkingRunning(true);
        resultMessage.setTaskAction("准备 Agent 任务");
        clearAiResult();
        resetLiveOutput("AI 实时输出");
        setBusy(true, "AI 正在分析需求...");
        SwingWorker<AutoResult, String> worker = new SwingWorker<AutoResult, String>() {
            private final long startedAt = System.currentTimeMillis();
            private volatile String answerPreview = "";
            private volatile int receivedChars;
            private final StringBuilder thoughts = new StringBuilder();
            private List<SelectedFile> documentPreviewFiles;
            private volatile AiChangeResponse partialDocument;
            private final List<String> agentSteps = new ArrayList<String>();
            private final List<AgentTraceStep> agentTrace = new ArrayList<AgentTraceStep>();
            private boolean sawLiveOutput;
            private int structuredOutputChars;
            private int lastStructuredProgressChars;
            private final List<AgentTraceStep> visibleProgressTrace = new ArrayList<AgentTraceStep>();
            private String lastDisplayedProgress = "准备 Agent 请求";
            private int progressSequence;

            private OpenAiCompatibleClient.StreamListener streamListener() {
                return new OpenAiCompatibleClient.StreamListener() {
                    @Override
                    public void onDelta(String delta) {
                        // Change responses are JSON for the client, not chat text for the user.
                        // Keep the raw stream out of the visible output panel and show only progress.
                        structuredOutputChars += delta == null ? 0 : delta.length();
                        if (structuredOutputChars - lastStructuredProgressChars >= 512) {
                            lastStructuredProgressChars = structuredOutputChars;
                            publish("正在生成修改预览，已接收 " + structuredOutputChars + " 个字符...");
                        }
                    }

                    @Override
                    public void onStructuredRetry() {
                        publish("模型结构化输出不完整，正在自动重新生成...");
                    }
                    @Override public void onProgress(String message) { publish(message); }
                    @Override public void onDocumentChunk(String path, String content, int count, int goal) {
                        final List<SelectedFile> files = documentPreviewFiles;
                        if (files == null || files.size() != 1) return;
                        final AiChangeResponse preview = OpenAiCompatibleClient.documentResponse(files.get(0), content,
                                "长文档增量草稿：" + count + " / " + goal + " 字；中断后可应用已完成部分，再继续补充。");
                        try { new ChangeValidator(projectRoot).bindAndValidate(preview.getChanges(), files); }
                        catch (IOException ex) { publish("草稿已保存，暂无法绑定预览：" + ex.getMessage()); return; }
                        partialDocument = preview;
                        SwingUtilities.invokeLater(() -> {
                            if (isCancelled() || isDone()) return;
                            lastSelectedFiles = files;
                            showResponse(preview);
                            applyButton.setEnabled(false); applyInlineButton.setEnabled(false);
                            applyAllInlineButton.setEnabled(false); discardInlineButton.setEnabled(false);
                            restoreButton.setEnabled(false);
                            resultMessage.setChangedPaths(changePathList(preview.getChanges()));
                        });
                    }
                };
            }

            @Override
            protected AutoResult doInBackground() throws Exception {
                OpenAiCompatibleClient client = contextClient(requestConfig, false);
                client.setWorkspaceMode(workspaceMode);
                client.setResponsePreviewListener((text, chars) -> {
                    if (isCancelled()) return;
                    answerPreview = text; receivedChars = chars;
                    publish(RESPONSE_PREVIEW_EVENT);
                });
                client.setReasoningListener(delta -> {
                    if (isCancelled()) return;
                    synchronized(thoughts) { thoughts.append(delta); }
                    publish(THINKING_OUTPUT_EVENT + delta);
                });
                client.setContextProgressListener(message -> publish(message));
                client.setWorkspaceMode(workspaceMode);
                client.setMessageAttachments(MessageAttachmentTray.read(messageFiles, config.getMaxFileBytes(), config.getMaxTotalBytes()));
                List<String> visualPaths = new ArrayList<String>();
                for (String path : selectedNodePathList(selectedNodes)) {
                    if (path.toLowerCase(java.util.Locale.ENGLISH).matches(".*\\.(png|jpe?g|gif|bmp|webp|pdf)$")) visualPaths.add(path);
                }
                // Visual references are optional, unlike mandatory modification targets.
                client.setVisualAttachments(visualPaths.isEmpty()||selectedNodes.size()>2
                        ? new ArrayList<SelectedFile>() : readSelectedFilesByPaths(visualPaths));
                publish("AI 正在判断如何处理本次需求...");
                // The agent itself plans from the actual tools and observations. A separate LLM
                // classification pass was both redundant and a source of incorrect routing.
                String intentName = com.company.aicoding.extension.SkillDraft.isCreationRequest(requirement)
                        || com.company.aicoding.office.OfficeTools.isOfficeRequest(requirement)||!com.company.aicoding.office.OfficeTemplates.guidance("office".equals(workspaceMode)?officeTemplate:"").isEmpty()?"inspect":AgentIntentResolver.isExecutionRequest(requirement)
                        ? "execute"
                        : (AgentIntentResolver.isExplicitModificationRequest(requirement) ? "modify" : "inspect");
                agentSteps.add("任务由 AI 自主规划" + ("modify".equals(intentName)
                        ? "；已识别到明确的修改请求。" : "。"));
                agentTrace.add(new AgentTraceStep(0, "taskStart", intentName,
                        "由同一 Agent 根据工具观察决定后续步骤"));
                List<String> forcedModifyPaths = "modify".equals(intentName)
                        ? inferExplicitModifyPaths(requirement, new ArrayList<String>())
                        : new ArrayList<String>();
                if (!forcedModifyPaths.isEmpty()) {
                    publish("AI 已识别修改目标，正在生成修改预览...");
                    agentSteps.add("定位修改文件：" + forcedModifyPaths);
                    agentTrace.add(new AgentTraceStep(0, "selectTargets", forcedModifyPaths.toString(), "已定位目标文件"));
                    List<SelectedFile> selectedFiles = readSelectedFilesByPaths(forcedModifyPaths);
                    documentPreviewFiles = selectedFiles;
                    AiChangeResponse response = generateAndValidateChanges(client, requirement, selectedFiles,
                            conversationContext, agentSteps, agentTrace, streamListener());
                    agentSteps.add("生成修改预览：" + changePathList(response.getChanges()));
                    agentTrace.add(new AgentTraceStep(0, "generateChanges", changePathList(response.getChanges()).toString(), "已生成预览"));
                    return AutoResult.changes(response, selectedFiles, agentSteps, agentTrace);
                }
                List<String> selectedPathHints = selectedNodePathList(selectedNodes);
                AgentRuntime runtime = new AgentRuntime(config, client, agentToolRegistry, projectRoot,
                        new AgentRuntime.ToolExecutor() {
                            @Override
                            public String execute(AgentAction action) throws Exception {
                                String actionName = action.getAction() == null ? "" : action.getAction().trim();
                                if ("runCommand".equals(actionName)) {
                                    return executeConfirmedCommand(action);
                                }
                                if ("startCommand".equals(actionName)) {
                                    return startConfirmedCommand(action);
                                }
                                if("startInteractiveCommand".equals(actionName))return startInteractiveCommand(action);
                                if ("writeCommandInput".equals(actionName)) {
                                    return writeCommandInput(action);
                                }
                                if ("readCommandOutput".equals(actionName)) {
                                    return readCommandOutput(action);
                                }
                                if ("stopCommand".equals(actionName)) {
                                    return stopCommand(action);
                                }
                                return executeAgentTool(action);
                            }
                        },
                        new AgentRuntime.FileReader() {
                            @Override
                            public List<SelectedFile> read(List<String> paths, boolean allowMissing) throws IOException {
                                return readSelectedFilesByPaths(paths, allowMissing);
                            }
                        },
                        new AgentRuntime.ChangeGenerator() {
                            @Override
                            public AgentRuntime.ChangeResult generate(String task, List<SelectedFile> files,
                                                                       String context, List<String> steps,
                                                                       List<AgentTraceStep> trace,
                                                                       AgentRuntime.Listener listener) throws Exception {
                                documentPreviewFiles = files;
                                AiChangeResponse response = generateAndValidateChanges(client, task, files, context,
                                        steps, trace, streamListener());
                                return new AgentRuntime.ChangeResult(response, files);
                            }
                        });
                AgentRuntime.Result runtimeResult = runtime.run(requirement, conversationContext, intentName,
                        selectedPathHints, new AgentRuntime.Listener() {
                            @Override
                            public void onProgress(String message) {
                                publish(message);
                            }

                            @Override
                            public void onDelta(String delta) {
                                publish(LIVE_OUTPUT_EVENT + delta);
                            }
                        });
                if (runtimeResult.hasChanges()) {
                    return AutoResult.changes(runtimeResult.getChanges().getResponse(),
                            runtimeResult.getChanges().getFiles(), runtimeResult.getSteps(), runtimeResult.getTrace());
                }
                return AutoResult.answer(runtimeResult.getAnswer(), runtimeResult.getSteps(), runtimeResult.getTrace());

                /* Legacy loop retained below only as a source-compatible fallback while
                 * older serialized workers are drained; all new Agent tasks use AgentRuntime. */
                /*
                OpenAiCompatibleClient.AgentSession agentSession = client.startAgentSession(agentRequirement, conversationContext);
                AutoModifyTargetResolver targetResolver = new AutoModifyTargetResolver();
                Set<String> observedModifyPaths = new LinkedHashSet<String>();
                Set<String> executedActionKeys = new LinkedHashSet<String>();
                boolean commandAttempted = false;
                int maxTurns = "execute".equals(intentName)
                        ? Math.max(config.getAgentMaxTurns(), 12) : config.getAgentMaxTurns();
                for (int turn = 1; turn <= maxTurns; turn++) {
                    publish("AI 第 " + turn + " 轮：等待模型决定下一步...");
                    AgentAction action = client.decideAgentAction(agentSession, agentRequirement, conversationContext,
                             observations.toString() + "\n\n当前客户端注册的工具：\n"
                                     + agentToolRegistry.describeForPrompt());
                    String actionName = action.getAction() == null ? "" : action.getAction().trim();
                    String decisionSource = action.isNativeToolCall() ? "原生工具调用" : "JSON 兼容调用";
                    if ("finish".equals(actionName)) {
                        if ("execute".equals(intentName) && !commandAttempted) {
                            String feedback = "用户明确要求实际执行任务，但你尚未调用 runCommand 或 startCommand。"
                                    + "不能只提供运行方法；请调用合适的命令工具，或让客户端返回具体的安全拒绝原因。";
                            observations.append("\n--- turn ").append(turn)
                                    .append(" action=finish rejected ---\n").append(feedback).append('\n');
                            client.recordAgentFeedback(agentSession, feedback);
                            agentSteps.add("第 " + turn + " 轮：拒绝未执行命令的普通回答。");
                            agentTrace.add(new AgentTraceStep(turn, "finishRejectedNoCommand", "",
                                    "执行任务必须先尝试命令工具"));
                            continue;
                        }
                        if ("modify".equals(intentName)) {
                            if (!observedModifyPaths.isEmpty()) {
                                publish("AI 已根据观察到的文件生成修改预览...");
                                agentSteps.add("第 " + turn + " 轮：模型尝试结束，但已观察到可修改文件，自动进入预览 "
                                        + observedModifyPaths);
                                agentTrace.add(new AgentTraceStep(turn, "finishConvertedToModify",
                                        observedModifyPaths.toString(), "修改任务不能只返回聊天回答"));
                                List<SelectedFile> selectedFiles = readSelectedFilesByPaths(new ArrayList<String>(observedModifyPaths));
                                AiChangeResponse response = generateAndValidateChanges(client, requirement, selectedFiles,
                                        conversationContext + "\n\nAI 观察：\n" + observations.toString(),
                                        agentSteps, agentTrace, streamListener());
                                agentSteps.add("生成修改预览：" + changePathList(response.getChanges()));
                                agentTrace.add(new AgentTraceStep(turn, "generateChanges",
                                        changePathList(response.getChanges()).toString(), "已生成预览"));
                                return AutoResult.changes(response, selectedFiles, agentSteps, agentTrace);
                            }
                            observations.append("\n--- turn ").append(turn).append(" action=finish rejected ---\n");
                            observations.append("当前任务是修改类任务，不能用普通聊天完成。必须定位目标文件并返回 modifyFiles；如果不能修改，需要说明无法定位的具体原因。\n");
                            agentSteps.add("第 " + turn + " 轮：拒绝普通完成，修改任务必须生成可应用修改。");
                            agentTrace.add(new AgentTraceStep(turn, "finishRejected", "", "修改任务不能用普通回答完成"));
                            continue;
                        }
                        String finishMessage = action.getMessage();
                        if (finishMessage == null || finishMessage.trim().length() == 0) {
                            // An empty finish action is not a usable answer. Continue the
                            // loop so the model can inspect more context or answer later.
                            observations.append("\n--- turn ").append(turn)
                                    .append(" action=finish rejected ---\n")
                                    .append("The model returned finish without a user-visible message. Continue reasoning and return a non-empty final answer.\n");
                            agentSteps.add("第 " + turn + " 轮：模型返回空完成消息，继续获取有效回答。");
                            agentTrace.add(new AgentTraceStep(turn, "finishRejectedEmptyMessage", "",
                                    "finish 没有返回可显示的回答"));
                            continue;
                        }
                        agentSteps.add("第 " + turn + " 轮：完成回答。");
                        agentTrace.add(new AgentTraceStep(turn, "finish", "", "完成回答"));
                        return AutoResult.answer(finishMessage, agentSteps, agentTrace);
                    }
                    if ("modifyFiles".equals(actionName) || "createFiles".equals(actionName)) {
                        if ("execute".equals(intentName)) {
                            String feedback = "当前目标是执行现有项目或文件，不是修改代码。"
                                    + "不要调用 modifyFiles/createFiles，请使用 runCommand；交互式程序使用 startCommand。";
                            client.recordAgentToolResult(agentSession, action, feedback);
                            client.recordAgentFeedback(agentSession, feedback);
                            observations.append("\n--- turn ").append(turn).append(" action=")
                                    .append(actionName).append(" rejected ---\n").append(feedback).append('\n');
                            agentSteps.add("第 " + turn + " 轮：拒绝把执行请求转换为代码修改。");
                            agentTrace.add(new AgentTraceStep(turn, actionName + "Rejected", summarizeActionInput(action),
                                    "执行任务不能自动改写文件"));
                            continue;
                        }
                        boolean createFiles = "createFiles".equals(actionName);
                        publish(createFiles ? "AI 正在生成新文件预览..." : "AI 已定位文件，正在生成修改预览...");
                        agentSteps.add("第 " + turn + " 轮：准备" + (createFiles ? "创建 " : "修改 ") + action.getPaths());
                        agentTrace.add(new AgentTraceStep(turn, actionName, summarizeActionInput(action),
                                createFiles ? "准备创建文件" : "准备修改文件"));
                        List<SelectedFile> selectedFiles;
                        try {
                            selectedFiles = readSelectedFilesByPaths(action.getPaths(), createFiles);
                        } catch (IOException pathError) {
                            String toolError = "未执行 " + actionName + "：" + oneLine(pathError.getMessage(), 300)
                                    + "。请改用项目内有效的相对路径，或先搜索/读取目标文件。";
                            client.recordAgentToolResult(agentSession, action, toolError);
                            observations.append("\n--- turn ").append(turn).append(" action=")
                                    .append(actionName).append(" rejected ---\n").append(toolError).append('\n');
                            agentSteps.add("第 " + turn + " 轮：拒绝非法修改目标，继续定位文件。");
                            agentTrace.add(new AgentTraceStep(turn, actionName + "Rejected", summarizeActionInput(action),
                                    "路径无效，已回传模型继续定位"));
                            continue;
                        }
                        AiChangeResponse response = generateAndValidateChanges(client, requirement, selectedFiles,
                                conversationContext + "\n\nAI 观察：\n" + observations.toString(),
                                agentSteps, agentTrace, streamListener());
                        agentSteps.add("生成修改预览：" + changePathList(response.getChanges()));
                        agentTrace.add(new AgentTraceStep(turn, "generateChanges", changePathList(response.getChanges()).toString(),
                                "已生成预览"));
                        return AutoResult.changes(response, selectedFiles, agentSteps, agentTrace);
                    }
                    String actionKey = agentActionKey(action);
                    if (shouldDeduplicateAgentAction(actionName) && !executedActionKeys.add(actionKey)) {
                        String repeatMessage = "重复工具调用已跳过：" + describeAgentAction(action)
                                + "。请基于已有观察选择不同工具、缩小范围，或给出最终回答。";
                        client.recordAgentToolResult(agentSession, action, repeatMessage);
                        observations.append("\n--- turn ").append(turn).append(" action=")
                                .append(actionName).append(" skipped ---\n");
                        observations.append(repeatMessage).append('\n');
                        agentSteps.add("第 " + turn + " 轮：" + repeatMessage);
                        agentTrace.add(new AgentTraceStep(turn, "skipRepeatedAction", summarizeActionInput(action),
                                "重复工具调用已跳过"));
                        continue;
                    }
                    publish("AI 第 " + turn + " 轮：执行 " + actionName);
                    String result;
                    try {
                    if ("runCommand".equals(actionName)) {
                        commandAttempted = true;
                        result = executeConfirmedCommand(action);
                    } else if ("startCommand".equals(actionName)) {
                        commandAttempted = true;
                        result = startConfirmedCommand(action);
                    } else if ("writeCommandInput".equals(actionName)) {
                        result = writeCommandInput(action);
                    } else if ("readCommandOutput".equals(actionName)) {
                        result = readCommandOutput(action);
                    } else if ("stopCommand".equals(actionName)) {
                        result = stopCommand(action);
                    } else if ("projectSummary".equals(actionName)) {
                        result = agentToolRegistry.execute(projectRoot, action);
                    } else if ("listProjectTree".equals(actionName)) {
                        result = agentToolRegistry.execute(projectRoot, action);
                    } else if ("findFiles".equals(actionName)) {
                        result = agentToolRegistry.execute(projectRoot, action);
                    } else if ("fileOutline".equals(actionName)) {
                        result = agentToolRegistry.execute(projectRoot, action);
                    } else if ("readSymbol".equals(actionName)) {
                        result = agentToolRegistry.execute(projectRoot, action);
                    } else if ("readFiles".equals(actionName)) {
                        result = agentToolRegistry.execute(projectRoot, action);
                    } else if ("readFileRange".equals(actionName)) {
                        String path = action.getPaths().isEmpty() ? null : action.getPaths().get(0);
                        result = agentToolRegistry.execute(projectRoot, action);
                    } else if ("readAroundText".equals(actionName)) {
                        result = agentToolRegistry.execute(projectRoot, action);
                    } else if ("searchText".equals(actionName)) {
                        result = agentToolRegistry.execute(projectRoot, action);
                    } else {
                        result = executeAgentTool(action);
                    }
                    } catch (Exception toolFailure) {
                        result = "工具执行失败：" + oneLine(unwrap(toolFailure).getMessage(), 500)
                                + "。请根据这个错误调整参数或选择其他工具，不要假设工具已经成功。";
                    }
                    observations.append("\n--- turn ").append(turn).append(" action=")
                            .append(actionName).append(" ---\n");
                    observations.append(result);
                    client.recordAgentToolResult(agentSession, action, result);
                    if("officeRenderPages".equals(actionName)&&result.startsWith("{")){try{client.recordOfficeAuditImages(agentSession,projectRoot,result);agentSteps.add("审核页面图已附加到下一次模型请求；仅代表已发送，不代表审核通过。");}catch(IOException auditFailure){client.recordAgentFeedback(agentSession,"审核图像未发送成功："+auditFailure.getMessage()+"；不能声称完成视觉审核。");}}
                    if ("modify".equals(intentName)) {
                        List<String> observedPaths = targetResolver.collectObservedFiles(projectRoot, action, result);
                        if (!observedPaths.isEmpty()) {
                            observedModifyPaths.addAll(observedPaths);
                            observations.append("\nObserved writable candidates: ")
                                    .append(observedModifyPaths).append('\n');
                        }
                    }
                    agentSteps.add("第 " + turn + " 轮（" + decisionSource + "）：" + describeAgentAction(action)
                            + "；" + summarizeAgentToolResult(actionName, result));
                    agentTrace.add(new AgentTraceStep(turn, actionName, decisionSource + "；" + summarizeActionInput(action),
                            summarizeAgentToolResult(actionName, result)));
                    if (observations.length() > config.getMaxContextChars()) {
                        observations = new StringBuilder(ContextBudgeter.fitAgentObservations(
                                observations.toString(), config.getMaxContextChars()));
                    }
                }
                publish("AI 正在整理已有观察...");
                if ("modify".equals(intentName)) {
                    if (!observedModifyPaths.isEmpty()) {
                        publish("AI 已根据观察到的文件生成修改预览...");
                        agentSteps.add("达到轮次上限，但已观察到可修改文件，自动进入预览 "
                                + observedModifyPaths);
                        agentTrace.add(new AgentTraceStep(0, "loopLimitConvertedToModify",
                                observedModifyPaths.toString(), "修改任务达到轮次上限后进入预览"));
                        List<SelectedFile> selectedFiles = readSelectedFilesByPaths(new ArrayList<String>(observedModifyPaths));
                        AiChangeResponse response = generateAndValidateChanges(client, requirement, selectedFiles,
                                conversationContext + "\n\nAI 观察：\n" + observations.toString(),
                                agentSteps, agentTrace, streamListener());
                        agentSteps.add("生成修改预览：" + changePathList(response.getChanges()));
                        agentTrace.add(new AgentTraceStep(0, "generateChanges",
                                changePathList(response.getChanges()).toString(), "已生成预览"));
                        return AutoResult.changes(response, selectedFiles, agentSteps, agentTrace);
                    }
                    return AutoResult.answer("AI 判断这是修改任务，但没有可靠定位到可修改文件，因此没有生成可应用的修改预览。请补充目标文件路径，或先让 AI 查看相关目录后再修改。",
                            agentSteps, agentTrace);
                }
                return AutoResult.answer(client.summarizeAgentObservationsStream(requirement, conversationContext,
                        observations.toString(), streamListener()), agentSteps, agentTrace);
                */
            }
            @Override
            protected void process(List<String> chunks) {
                String progress = null;
                for (String chunk : chunks) {
                    if (chunk.startsWith(RESPONSE_PREVIEW_EVENT)) {
                        if (!isDone()) resultMessage.setContent(answerPreview);
                    } else if (chunk.startsWith(THINKING_OUTPUT_EVENT)) {
                        synchronized(thoughts) { resultMessage.setThinkingContent(thoughts.toString()); }
                    } else if (chunk.startsWith(LIVE_OUTPUT_EVENT)) {
                        sawLiveOutput = true;
                        if (!isDone() && answerPreview.isEmpty()) resultMessage.setContent(resultMessage.getContent() + chunk.substring(LIVE_OUTPUT_EVENT.length()));
                    } else {
                        progress = chunk;
                    }
                }
                if (progress != null && !isDone()) {
                    setStatus(progress);
                    // Show a short, moving timeline. This keeps useful progress visible without
                    // restoring the old flood of raw taskStart/agentProgress protocol labels.
                    if (!progress.startsWith("上下文") && !progress.contains("已接收") && !progress.equals(lastDisplayedProgress)) {
                        lastDisplayedProgress = progress;
                        progressSequence++;
                        visibleProgressTrace.add(new AgentTraceStep(0, "进度 " + progressSequence, "", progress));
                        while (visibleProgressTrace.size() > 8) {
                            visibleProgressTrace.remove(0);
                        }
                    }
                    if (resultMessage != null) {
                        resultMessage.setTaskStatus("running");
                        resultMessage.setTaskAction("已用时 " + (System.currentTimeMillis() - startedAt) / 1000
                                + " 秒 · " + lastDisplayedProgress);
                    }
                }
                if (resultMessage != null) {
                    if (!isDone()) {
                        String status = "已用时 " + (System.currentTimeMillis() - startedAt) / 1000
                                + " 秒 · " + lastDisplayedProgress;
                        resultMessage.setTaskAction(status);
                        setStatus(status + (progress == null ? "" : " · " + progress));
                    }
                    resultMessage.setAgentSteps(agentSteps);
                    resultMessage.setAgentTrace(new ArrayList<AgentTraceStep>(visibleProgressTrace));
                    updateConversationArea();
                }
            }

            @Override
            protected void done() {
                try {
                    AutoResult result = get();
                    synchronized(thoughts) { resultMessage.setThinkingContent(thoughts.toString()); }
                    resultMessage.setThinkingRunning(false);
                    if (result.hasChanges()) {
                        lastSelectedFiles = result.selectedFiles;
                        showResponse(result.response);
                        if (resultMessage != null) {
                            resultMessage.setTaskStatus("completed");
                            resultMessage.setTaskAction("等待用户确认写入");
                            resultMessage.setContent(result.response.getSummary() == null
                                    ? "AI 已生成修改预览。" : result.response.getSummary());
                            resultMessage.setChangedPaths(changePathList(result.response.getChanges()));
                            resultMessage.setAgentSteps(result.agentSteps);
                            resultMessage.setAgentTrace(result.agentTrace);
                            saveConversationState();
                            updateConversationArea();
                        }
                        setStatus("AI 已生成修改预览");
                    } else {
                        if (result.answer == null || result.answer.trim().length() == 0) {
                            throw new IOException("AI 没有收到可显示的回答，模型可能返回了空内容，请重试。 ");
                        }
                        if (resultMessage != null) {
                            resultMessage.setTaskStatus("completed");
                            resultMessage.setTaskAction("已完成回答");
                            if (!sawLiveOutput) {
                                appendLiveOutput(result.answer);
                            }
                            resultMessage.setContent(result.answer);
                            resultMessage.setAgentSteps(result.agentSteps);
                            resultMessage.setAgentTrace(result.agentTrace);
                            resultMessage.setApplied(true);
                            saveConversationState();
                            updateConversationArea();
                        }
                        setStatus("AI 处理完成");
                    }
                    codingAttachments.consume(messageFiles);
                } catch (Exception ex) {
                    codingAttachments.restore(attachmentScope, messageFiles);
                    synchronized(thoughts) { resultMessage.setThinkingContent(thoughts.toString()); }
                    resultMessage.setThinkingRunning(false);
                    if (partialDocument != null && documentPreviewFiles != null) {
                        lastSelectedFiles = documentPreviewFiles;
                        showResponse(partialDocument);
                        resultMessage.setChangedPaths(changePathList(partialDocument.getChanges()));
                    }
                    if (isCancelled()) {
                        if (resultMessage != null) {
                            resultMessage.setTaskStatus("cancelled");
                            resultMessage.setTaskAction("用户中断任务");
                            resultMessage.setContent("AI 处理已中断。" + (partialDocument == null ? "" : "已完成文档部分保留在修改预览中，可应用后继续补充。"));
                            resultMessage.setAgentSteps(agentSteps);
                            resultMessage.setAgentTrace(agentTrace);
                            saveConversationState();
                            updateConversationArea();
                        }
                        setStatus("自动观察已中断");
                    } else {
                        Throwable cause = unwrap(ex);
                        if (resultMessage != null) {
                            resultMessage.setTaskStatus("failed");
                            resultMessage.setTaskAction("任务失败");
                            String hint = com.company.aicoding.ai.ModelConfigurationCheck.failureHint(cause);
                            String detail = hint != null ? hint + " 可通过设置检查模型配置。" : (cause.getMessage() == null ? cause.toString() : cause.getMessage());
                            resultMessage.setContent("AI 处理失败：" + oneLine(detail, 500));
                            resultMessage.setAgentSteps(agentSteps);
                            resultMessage.setAgentTrace(agentTrace);
                            saveConversationState();
                            updateConversationArea();
                        }
                        showError("AI 处理失败", cause);
                    }
                } finally {
                    // A visible startCommand terminal belongs to the user after the Agent has
                    // returned. Do not close it merely because this planning worker finished.
                    if (isCancelled()) {
                        commandExecutor.stopAllSessions();
                        interactiveExecutor.stopAllSessions();
                    }
                    setBusy(false, null);
                    currentWorker = null;
                }
            }
        };
        currentWorker = worker;
        worker.execute();
        startResponseClock(worker, resultMessage, false);
    }

    private AiChangeResponse generateAndValidateChanges(OpenAiCompatibleClient client, String requirement,
                                                        List<SelectedFile> selectedFiles,
                                                        String conversationContext,
                                                        List<String> agentSteps) throws IOException {
        return generateAndValidateChanges(client, requirement, selectedFiles, conversationContext,
                agentSteps, null, null);
    }

    private AiChangeResponse generateAndValidateChanges(OpenAiCompatibleClient client, String requirement,
                                                        List<SelectedFile> selectedFiles,
                                                        String conversationContext,
                                                        List<String> agentSteps,
                                                        List<AgentTraceStep> agentTrace) throws IOException {
        return generateAndValidateChanges(client, requirement, selectedFiles, conversationContext,
                agentSteps, agentTrace, null);
    }

    private AiChangeResponse generateAndValidateChanges(OpenAiCompatibleClient client, String requirement,
                                                        List<SelectedFile> selectedFiles,
                                                        String conversationContext,
                                                        List<String> agentSteps,
                                                        List<AgentTraceStep> agentTrace,
                                                        OpenAiCompatibleClient.StreamListener streamListener)
            throws IOException {
        String requestMetrics = modelRequestMetrics(requirement, selectedFiles, conversationContext);
        if (agentSteps != null) {
            agentSteps.add(requestMetrics);
        }
        if (agentTrace != null) {
            agentTrace.add(new AgentTraceStep(0, "requestContext", "", requestMetrics));
        }
        auditLogger.log("ai_request_context", requestMetrics);
        AiChangeResponse response = null;
        try {
            response = streamListener == null
                    ? client.generateChanges(requirement, selectedFiles, conversationContext)
                    : client.generateChangesStream(requirement, selectedFiles, conversationContext, streamListener);
            new ChangeValidator(projectRoot).bindAndValidate(response.getChanges(), selectedFiles);
            return response;
        } catch (IOException ex) {
            if (ex instanceof com.company.aicoding.ai.PartialOutputRecoveryException
                    || (ex.getMessage() != null && ex.getMessage().startsWith("长文档暂停"))) throw ex;
            if (response == null && !isMalformedChangeResponse(ex)) {
                throw ex;
            }
            String validationError = ex.getMessage() == null ? "客户端无法安全应用本次修改" : ex.getMessage();
            if (agentSteps != null) {
                agentSteps.add("首次结构化结果不完整或无法安全应用，已自动重试。");
            }
            if (agentTrace != null) {
                agentTrace.add(new AgentTraceStep(0, "retryChanges", "validation failed",
                        "首次结构化结果不完整或未通过安全校验，已自动重试"));
            }
            auditLogger.log("ai_retry_invalid_changes", "selectedCount=" + selectedFiles.size()
                    + " reason=" + oneLine(validationError, 300));
            String retryRequirement = buildRetryRequirement(requirement, validationError);
            try {
                AiChangeResponse retryResponse = streamListener == null
                        ? client.generateChanges(retryRequirement, selectedFiles,
                        appendRetryContext(conversationContext, response))
                        : client.generateChangesStream(retryRequirement, selectedFiles,
                        appendRetryContext(conversationContext, response), streamListener);
                new ChangeValidator(projectRoot).bindAndValidate(retryResponse.getChanges(), selectedFiles);
                if (agentSteps != null) {
                    agentSteps.add("自动重试成功，获得修改：" + changePathList(retryResponse.getChanges()));
                }
                if (agentTrace != null) {
                    agentTrace.add(new AgentTraceStep(0, "retryChanges", changePathList(retryResponse.getChanges()).toString(),
                            "自动重试成功"));
                }
                return retryResponse;
            } catch (IOException retryEx) {
                auditLogger.log("ai_retry_invalid_changes_failed", "selectedCount=" + selectedFiles.size()
                        + " reason=" + oneLine(retryEx.getMessage(), 300));
                IOException userFacingError = new IOException(
                        buildChangeGenerationFailureMessage(retryEx));
                userFacingError.initCause(retryEx);
                throw userFacingError;
            }
        }
    }

    private boolean isMalformedChangeResponse(IOException error) {
        String message = error == null || error.getMessage() == null ? "" : error.getMessage();
        return message.contains("不是合法 JSON") || message.contains("完整合法 JSON");
    }

    private String modelRequestMetrics(String requirement, List<SelectedFile> selectedFiles,
                                       String conversationContext) {
        int fileChars = 0;
        int fileCount = selectedFiles == null ? 0 : selectedFiles.size();
        if (selectedFiles != null) {
            for (SelectedFile file : selectedFiles) {
                if (file != null && file.getContent() != null) {
                    fileChars += file.getContent().length();
                }
            }
        }
        int requirementChars = requirement == null ? 0 : requirement.length();
        int historyChars = conversationContext == null ? 0 : conversationContext.length();
        int promptBudget = (int) Math.min(160000L,
                Math.max(40000L, (long) config.getMaxContextChars() * 4L));
        return "模型请求上下文：需求 " + requirementChars + " 字符，历史 " + historyChars
                + " 字符，文件 " + fileCount + " 个/" + fileChars + " 字符；"
                + "完整请求内容预算 " + promptBudget + " 字符。";
    }

    private String buildChangeGenerationFailureMessage(IOException error) {
        String message = error == null || error.getMessage() == null ? "" : error.getMessage();
        if (message.contains("不是合法 JSON") || message.contains("完整合法 JSON")) {
            return "AI 的结构化代码结果可能在结束前被截断，自动重试后仍无法解析，本次未写入任何文件。"
                    + "请在设置中适当增大 Max Tokens，或把需求拆成更小的修改后再试。";
        }
        return "AI 未能生成可安全应用的修改，本次未写入任何文件。请稍后重试，或补充更明确的修改位置。";
    }

    private String buildRetryRequirement(String requirement, String validationError) {
        StringBuilder builder = new StringBuilder();
        builder.append(requirement == null ? "" : requirement.trim()).append("\n\n");
        builder.append("系统反馈：上一次返回无效：")
                .append(validationError == null ? "没有返回可应用修改。" : validationError)
                .append('\n');
        builder.append("请重新返回完整、合法且紧凑的 JSON。changes 必须包含至少一个本次需要修改的已提供文件，")
                .append("不要只写 summary。对于已有文件优先使用 edits 局部修改，避免重复输出完整 newContent；")
                .append("只有新建文件或无法安全定位时才使用 newContent。不要输出 Markdown、解释或推理过程。");
        return builder.toString();
    }

    private String appendRetryContext(String conversationContext, AiChangeResponse invalidResponse) {
        StringBuilder builder = new StringBuilder();
        if (conversationContext != null && conversationContext.trim().length() > 0) {
            builder.append(conversationContext.trim()).append("\n\n");
        }
        builder.append("上一次模型返回被客户端拒绝，因为没有任何可应用 changes。");
        if (invalidResponse != null && invalidResponse.getSummary() != null
                && invalidResponse.getSummary().trim().length() > 0) {
            builder.append(" 上一次 summary：").append(invalidResponse.getSummary().trim());
        }
        return builder.toString();
    }

    private List<SelectedFile> readSelectedFilesByPaths(List<String> paths) throws IOException {
        return readSelectedFilesByPaths(paths, false);
    }

    private List<SelectedFile> readSelectedFilesByPaths(List<String> paths, boolean allowMissingFiles) throws IOException {
        if (paths == null || paths.isEmpty()) {
            throw new IllegalArgumentException("缺少需要读取的文件路径；这属于本地任务参数问题，并非模型连接失败。");
        }
        List<FileNode> nodes = new ArrayList<FileNode>();
        List<SelectedFile> missingFiles = new ArrayList<SelectedFile>();
        File canonicalRoot = projectRoot.getCanonicalFile();
        for (String path : paths) {
            if (path == null || path.trim().length() == 0) {
                continue;
            }
            String relativePath = ProjectPaths.normalizeSafeRelativeFilePath(canonicalRoot, path);
            File file = new File(canonicalRoot, relativePath).getCanonicalFile();
            FileContextReader.ensureInsideRoot(canonicalRoot, file);
            if (!file.isFile()) {
                if (allowMissingFiles && !file.exists()) {
                    missingFiles.add(new SelectedFile(file, relativePath, "", "UTF-8", false, true));
                    continue;
                }
                throw new IOException("AI 返回的路径不是文件：" + path);
            }
            nodes.add(new FileNode(file, relativePath, false));
        }
        if (nodes.isEmpty()) {
            if (!missingFiles.isEmpty()) {
                return missingFiles;
            }
            throw new IOException("AI 没有返回有效的可修改文件路径。");
        }
        List<SelectedFile> selectedFiles = new FileContextReader(projectRoot, config.getMaxFileBytes(), config.getMaxTotalBytes())
                .readSelectedFiles(nodes);
        selectedFiles.addAll(missingFiles);
        return selectedFiles;
    }

    private String executeAgentTool(AgentAction action)throws IOException{
        String name=action.getAction();
        if (com.company.aicoding.extension.SkillDraft.TOOL.equals(name)) {
            String path = com.company.aicoding.extension.SkillDraft.relativePath(action);
            if (!confirmAgentOperation("保存 Skill 草稿", path + "\n\n" + safeText(action.getMessage())
                    + "\n\n" + safeText(action.getInput()))) return "未执行：用户拒绝保存 Skill 草稿。";
            return agentToolRegistry.execute(projectRoot, action);
        }
        if(name.startsWith("mcp")){
            if(!mcpEnabled)return "未执行：用户尚未在输入区启用MCP。";
            if(!confirmAgentOperation("MCP工具访问",name+"\n"+safeText(action.getQuery())))return "未执行：用户拒绝MCP操作。";
        }
        if(name.startsWith("office")){
            if(action.getPaths().size()==1&&officePreview!=null&&officePreview.isNativeEditing(com.company.aicoding.office.OfficeTools.resolve(projectRoot,action.getPaths().get(0))))return "未执行：用户正在Office原生窗口编辑此文件，请先保存并结束原生编辑会话，避免模型与用户覆盖彼此的修改。";
            if(com.company.aicoding.office.OfficeCreationTools.requiresApproval(action)&&!confirmAgentOperation("办公文件操作",name+"\n"+action.getPaths()+"\n"+safeText(action.getQuery())))return "未执行：用户拒绝办公文件操作。";
            String result=agentToolRegistry.execute(projectRoot,action);
            boolean presentationSaved = name.equals("officePresentation") && result.startsWith("办公文件已保存：");
            if(action.getPaths().size()==1&&(name.equals("officeWrite")||name.equals("officePreview")||name.equals("officeCreateFromTemplate")||presentationSaved||name.equals("officeCom"))){File file=com.company.aicoding.office.OfficeTools.resolve(projectRoot,action.getPaths().get(0));RecentDocuments.record(file,name.equals("officePreview")?"预览":"生成/修改");}
            if((name.equals("officeWrite")||name.equals("officeCreateFromTemplate")||presentationSaved||name.equals("officeCom"))&&action.getPaths().size()==1){final String outputPath=action.getPaths().get(0);final File outputRoot=projectRoot;SwingUtilities.invokeLater(()->{if(projectRoot!=outputRoot)return;for(int n=conversationMessages.size()-1;n>=0;n--){ConversationMessage msg=conversationMessages.get(n);if(!"user".equals(msg.getRole())){List<String> outputs=new ArrayList<>(msg.getChangedPaths());if(!outputs.contains(outputPath)){outputs.add(outputPath);msg.setChangedPaths(outputs);saveConversationState();updateConversationArea();}break;}}});}
            if(name.equals("officeWrite")||name.equals("officeCreateFromTemplate")||presentationSaved||name.equals("officeAssets")){final File root=projectRoot;new SwingWorker<FileNode,Void>(){protected FileNode doInBackground()throws Exception{return projectScanner.scan(root);}protected void done(){if(projectRoot!=root)return;try{setTreeRoot(get());}catch(Exception ignored){}}}.execute();}
            if(name.equals("officeRender")&&result.startsWith("PDF预览已生成：")){File pdf=new File(projectRoot,result.substring("PDF预览已生成：".length()));RecentDocuments.record(pdf,"生成/修改");}
            return result;
        }
        if("startInteractiveCommand".equals(name))return startInteractiveCommand(action);
        if(name.matches("(?:deleteFile|moveFile|copyFile|restoreFile|createDirectory)")){
            if(!confirmAgentOperation("项目文件操作",name+"\n"+action.getPaths()+"\n"+safeText(action.getQuery())+"\n删除移入 .codewise-operations 恢复区；移动、复制不覆盖已有目标。"))return "未执行：用户拒绝文件操作。";
            String result=new com.company.aicoding.agent.AgentFileOperations().execute(projectRoot,action);
            final File root=projectRoot;
            new SwingWorker<FileNode,Void>(){protected FileNode doInBackground()throws Exception{return projectScanner.scan(root);}protected void done(){try{setTreeRoot(get());if(currentEditableFile!=null&&!currentEditableFile.getFile().exists()){currentEditableFile=null;originalArea.setText("");originalArea.setEditable(false);saveFileButton.setEnabled(false);editorFileLabel.setText("文件已移动或删除，请从文件树重新选择");}}catch(Exception e){auditLogger.log("file_operation_refresh_failed",e.getClass().getName());}}}.execute();
            return result;
        }
        if("fetchWebPage".equals(name)){
            String url=com.company.aicoding.agent.WebPageReader.validate(action.getQuery()).toString();
            if(!confirmAgentOperation("访问网页","将由当前电脑访问以下地址（可含内网页面），结果仅作为资料：\n"+url))return "未访问：用户拒绝网页请求。";
        }
        return agentToolRegistry.execute(projectRoot,action);
    }
    private boolean confirmAgentOperation(String title,String detail)throws IOException{
        return confirmAgentOperation(title,detail,false);
    }
    private boolean confirmAgentOperation(String title,String detail,boolean force)throws IOException{
        if(Thread.currentThread().isInterrupted())return false;
        if(config.isAutoApproveAgentActions()&&!force)return true;
        final boolean[] answer={false};Runnable prompt=()->answer[0]=OperationConfirmDialog.show(this,title,detail);
        try{if(SwingUtilities.isEventDispatchThread())prompt.run();else SwingUtilities.invokeAndWait(prompt);}catch(Exception e){throw new IOException("无法显示操作授权",e);}return answer[0];
    }
    private String executeConfirmedCommand(AgentAction action) throws IOException {
        String command = action == null ? "" : action.getCommand();
        String validationError = CommandSafetyValidator.validateConfirmedCommand(command);
        if (validationError.length() > 0) {
            return "未执行 runCommand：" + validationError;
        }
        int timeoutSeconds = action.getTimeoutSeconds() == null
                ? config.getTimeoutSeconds() : action.getTimeoutSeconds();
        if (!confirmCommandExecution(command, timeoutSeconds)) {
            return "未执行 runCommand：用户拒绝了本次命令执行。请根据已有结果继续回答，或提出更安全的命令。";
        }
        beginTerminalCommand(command);
        try {
            String token=terminalDock.begin(command);
            final java.nio.file.Path log=createCommandLog();
            com.company.aicoding.agent.LocalCommandExecutor.SessionResult result=commandExecutor.startSession(projectRoot,command,timeoutSeconds,100,delta->recordTerminalOutput(token,log,delta));
            terminalDock.bind(token,result.getSessionId(),result.toToolResult());StringBuilder output=new StringBuilder(result.getOutput());
            while(result.isRunning()){
                result=commandExecutor.readSession(result.getSessionId(),500);
                output.append(result.getOutput());if(output.length()>20000)output.delete(0,output.length()-20000);
            }
            String state=result.toToolResult();terminalDock.bind(token,result.getSessionId(),state);
            return state+"\n本次命令输出（最多最近20000字符）：\n"+output+"\n完整日志="+projectRoot.toPath().relativize(log);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("命令执行被中断。", ex);
        }
    }

    private String startConfirmedCommand(AgentAction action) throws IOException {
        String command = action == null ? "" : action.getCommand();
        String validationError = CommandSafetyValidator.validateConfirmedCommand(command);
        if (validationError.length() > 0) {
            return "未执行 startCommand：" + validationError;
        }
        int timeoutSeconds = action.getTimeoutSeconds() == null
                ? config.getTimeoutSeconds() : action.getTimeoutSeconds();
        if (!confirmCommandExecution(command, timeoutSeconds)) {
            return "未执行 startCommand：用户拒绝了本次命令执行。";
        }
        beginTerminalCommand(command);
        int waitMillis = action.getWaitMillis() == null ? 1000 : action.getWaitMillis();
        try {
            String token=terminalDock.begin(command);
            final java.nio.file.Path log=createCommandLog();
            com.company.aicoding.agent.LocalCommandExecutor.SessionResult result=commandExecutor.startSession(projectRoot, command, timeoutSeconds, waitMillis,delta->recordTerminalOutput(token,log,delta));
            terminalDock.bind(token,result.getSessionId(),result.toToolResult());return result.toToolResult()+"\n完整日志="+projectRoot.toPath().relativize(log);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("命令会话启动被中断。", ex);
        }
    }

    private String startInteractiveCommand(AgentAction action)throws IOException{
        if(action.getTimeoutSeconds()==null)action.setTimeoutSeconds(600);
        return startConfirmedCommand(action);
    }
    private java.nio.file.Path createCommandLog()throws IOException{
        java.nio.file.Path root=projectRoot.getCanonicalFile().toPath(),dir=root.resolve(".codewise-command-logs");
        if(java.nio.file.Files.isSymbolicLink(dir))throw new IOException("命令日志目录异常");java.nio.file.Files.createDirectories(dir);return java.nio.file.Files.createFile(dir.resolve(java.util.UUID.randomUUID()+".log"));
    }
    private void recordTerminalOutput(String token,java.nio.file.Path log,String delta){
        terminalDock.output(token,delta);
        try{java.nio.file.Files.write(log,delta.getBytes(java.nio.charset.StandardCharsets.UTF_8),java.nio.file.StandardOpenOption.APPEND);}catch(IOException ex){terminalDock.output(token,"\n[完整日志写入失败："+ex.getMessage()+"]\n");}
    }
    private String writeCommandInput(AgentAction action) throws IOException {
        try {
            String value=action==null?"":safeText(action.getInput());
            if(!value.isEmpty()){String error=CommandSafetyValidator.validateConfirmedCommand(value);if(!error.isEmpty())return "未发送："+error;}
            if(!confirmAgentOperation("向命令会话发送输入",value))return "未发送：用户拒绝命令输入。";
            if(action!=null&&interactiveSessions.contains(action.getSessionId())){
                String input=action.getInput()==null?"":action.getInput();
                if(!input.isEmpty()){String inputError=CommandSafetyValidator.validateConfirmedCommand(input);if(!inputError.isEmpty())return "未发送输入："+inputError;}
                return interactiveExecutor.writeSessionInput(action.getSessionId(),action.getInput(),Boolean.TRUE.equals(action.getAppendNewline()),action.getWaitMillis()==null?500:action.getWaitMillis()).toToolResult();
            }
            return commandExecutor.writeSessionInput(action == null ? "" : action.getSessionId(),
                    action == null ? "" : action.getInput(), action != null && Boolean.TRUE.equals(action.getAppendNewline()),
                    action == null || action.getWaitMillis() == null ? 500 : action.getWaitMillis()).toToolResult();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("读取命令会话被中断。", ex);
        }
    }

    private String readCommandOutput(AgentAction action) throws IOException {
        try {
            if(action!=null&&interactiveSessions.contains(action.getSessionId()))return interactiveExecutor.readSession(action.getSessionId(),action.getWaitMillis()==null?1000:action.getWaitMillis()).toToolResult();
            return commandExecutor.readSession(action == null ? "" : action.getSessionId(),
                    action == null || action.getWaitMillis() == null ? 1000 : action.getWaitMillis()).toToolResult();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("读取命令会话被中断。", ex);
        }
    }

    private String stopCommand(AgentAction action) throws IOException {
        try {
            if(action!=null&&interactiveSessions.contains(action.getSessionId()))return interactiveExecutor.stopSession(action.getSessionId()).toToolResult();
            return commandExecutor.stopSession(action == null ? "" : action.getSessionId()).toToolResult();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("停止命令会话被中断。", ex);
        }
    }

    private com.company.aicoding.agent.LocalCommandExecutor.OutputListener terminalOutputListener() {
        return new com.company.aicoding.agent.LocalCommandExecutor.OutputListener() {
            @Override
            public void onOutput(String delta) {
                appendTerminalText(delta);
            }
        };
    }

    private void beginTerminalCommand(String command) {
        String time = new SimpleDateFormat("HH:mm:ss").format(new Date());
        selectActivityTab(2);
        appendTerminalText("\n[" + time + "] " + projectRoot.getAbsolutePath() + "\n$ " + command + "\n");
    }

    private void appendTerminalText(final String text) {
        if (terminalArea == null || text == null || text.length() == 0) {
            return;
        }
        Runnable append = new Runnable() {
            @Override
            public void run() {
                if (terminalArea.getDocument().getLength() > 120000) {
                    terminalArea.replaceRange("[较早的终端输出已截断]\n", 0, 30000);
                }
                terminalArea.append(text);
                terminalArea.setCaretPosition(terminalArea.getDocument().getLength());
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            append.run();
        } else {
            SwingUtilities.invokeLater(append);
        }
    }

    private void resetLiveOutput(final String title) {
        if (liveOutputArea == null) {
            return;
        }
        Runnable reset = new Runnable() {
            @Override
            public void run() {
                liveOutputMarkdown = (title == null ? "实时模型输出" : title) + "\n\n";
                renderMarkdown(liveOutputArea, liveOutputMarkdown);
                liveOutputArea.setCaretPosition(liveOutputArea.getDocument().getLength());
                selectActivityTab(0);
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            reset.run();
        } else {
            SwingUtilities.invokeLater(reset);
        }
    }

    private void appendLiveOutput(final String text) {
        if (liveOutputArea == null || text == null || text.length() == 0) {
            return;
        }
        Runnable append = new Runnable() {
            @Override
            public void run() {
                liveOutputMarkdown += text;
                if (liveOutputMarkdown.length() > 120000) {
                    liveOutputMarkdown = "[较早的模型输出已截断]\n" + liveOutputMarkdown.substring(30000);
                }
                renderMarkdown(liveOutputArea, liveOutputMarkdown);
                liveOutputArea.setCaretPosition(liveOutputArea.getDocument().getLength());
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            append.run();
        } else {
            SwingUtilities.invokeLater(append);
        }
    }

    private void selectActivityTab(final int index) {
        if (activityTabs == null) {
            return;
        }
        Runnable select = new Runnable() {
            @Override
            public void run() {
                if (index >= 0 && index < activityTabs.getTabCount()) {
                    activityTabs.setSelectedIndex(index);
                }
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            select.run();
        } else {
            SwingUtilities.invokeLater(select);
        }
    }

    private boolean externalCommandPath(String command){return command!=null&&(command.contains("..")||command.contains("\\\\")||java.util.regex.Pattern.compile("(?i)[a-z]:[\\\\/]").matcher(command).find());}
    private boolean confirmCommandExecution(final String command, final int timeoutSeconds)
            throws IOException {
        if (Thread.currentThread().isInterrupted()) {
            return false;
        }
        if(config.isAutoApproveAgentActions())return true;
        final boolean[] approved = new boolean[]{false};
        Runnable prompt = new Runnable() {
            @Override
            public void run() {
                String message = "AI 请求执行本地命令。\n\n"
                        + "工作目录：" + projectRoot.getAbsolutePath() + "\n"
                        + "命令：" + command + "\n"
                        + "超时时间：" + timeoutSeconds + " 秒\n\n"
                        + "命令可能读取或修改项目文件，是否允许执行？";
                approved[0] = OperationConfirmDialog.show(MainFrame.this,"确认执行本地命令",message);
            }
        };
        try {
            if (SwingUtilities.isEventDispatchThread()) {
                prompt.run();
            } else {
                SwingUtilities.invokeAndWait(prompt);
            }
            return approved[0];
        } catch (Exception ex) {
            throw new IOException("无法显示命令执行确认框。", ex);
        }
    }

    private String describeAgentAction(AgentAction action) {
        if (action == null || action.getAction() == null) {
            return "未知动作";
        }
        String actionName = action.getAction().trim();
        if ("findFiles".equals(actionName)) {
            return "查找文件 " + safeText(action.getPattern());
        }
        if ("readFiles".equals(actionName)) {
            return "读取文件 " + action.getPaths();
        }
        if ("fileOutline".equals(actionName)) {
            return "查看文件大纲 " + action.getPaths();
        }
        if ("readSymbol".equals(actionName)) {
            return "read symbol " + safeText(action.getQuery()) + " " + action.getPaths();
        }
        if ("readFileRange".equals(actionName)) {
            return "读取片段 " + action.getPaths() + " "
                    + safeNumber(action.getStartLine()) + "-" + safeNumber(action.getEndLine());
        }
        if ("readAroundText".equals(actionName)) {
            return "读取关键词上下文 " + safeText(action.getQuery());
        }
        if ("searchText".equals(actionName)) {
            return "搜索文本 " + safeText(action.getQuery());
        }
        if ("listProjectTree".equals(actionName)) {
            return "查看项目结构";
        }
        if ("projectSummary".equals(actionName)) {
            return "查看项目概要";
        }
        if ("runCommand".equals(actionName)) {
            return "执行命令 " + safeText(action.getCommand());
        }
        if ("startCommand".equals(actionName)) {
            return "启动交互命令 " + safeText(action.getCommand());
        }
        if ("writeCommandInput".equals(actionName)) {
            return "写入命令会话 " + safeText(action.getSessionId()) + "："
                    + oneLine(action.getInput(), 80);
        }
        if ("readCommandOutput".equals(actionName)) {
            return "读取命令会话 " + safeText(action.getSessionId());
        }
        if ("stopCommand".equals(actionName)) {
            return "停止命令会话 " + safeText(action.getSessionId());
        }
        return actionName;
    }

    private String summarizeActionInput(AgentAction action) {
        if (action == null) {
            return "";
        }
        String actionName = action.getAction() == null ? "" : action.getAction().trim();
        if ("findFiles".equals(actionName)) {
            return safeText(action.getPattern());
        }
        if ("readFiles".equals(actionName) || "modifyFiles".equals(actionName)
                || "createFiles".equals(actionName) || "fileOutline".equals(actionName)) {
            return action.getPaths().toString();
        }
        if ("readSymbol".equals(actionName)) {
            return safeText(action.getQuery()) + " " + action.getPaths();
        }
        if ("readFileRange".equals(actionName)) {
            return action.getPaths() + " " + safeNumber(action.getStartLine())
                    + "-" + safeNumber(action.getEndLine());
        }
        if ("searchText".equals(actionName) || "readAroundText".equals(actionName)) {
            return safeText(action.getQuery());
        }
        if ("runCommand".equals(actionName)) {
            return safeText(action.getCommand());
        }
        if ("startCommand".equals(actionName)) {
            return safeText(action.getCommand());
        }
        if ("writeCommandInput".equals(actionName)) {
            return safeText(action.getSessionId()) + " input=" + oneLine(action.getInput(), 80);
        }
        if ("readCommandOutput".equals(actionName) || "stopCommand".equals(actionName)) {
            return safeText(action.getSessionId());
        }
        return "";
    }

    private boolean shouldDeduplicateAgentAction(String actionName) {
        return !("writeCommandInput".equals(actionName)
                || "readCommandOutput".equals(actionName)
                || "stopCommand".equals(actionName));
    }

    private String agentActionKey(AgentAction action) {
        if (action == null || action.getAction() == null) {
            return "";
        }
        return action.getAction().trim() + "|" + summarizeActionInput(action);
    }

    private String summarizeAgentToolResult(String actionName, String result) {
        String text = result == null ? "" : result.trim();
        int lines = text.length() == 0 ? 0 : text.split("\\r?\\n").length;
        if ("readFiles".equals(actionName) || "readFileRange".equals(actionName)
                || "readSymbol".equals(actionName)) {
            return "已读取内容 " + text.length() + " 字符，不在历史中保存完整代码";
        }
        if (text.length() == 0) {
            return "无返回内容";
        }
        String firstLine = text.split("\\r?\\n", 2)[0];
        if (firstLine.length() > 120) {
            firstLine = firstLine.substring(0, 120) + "...";
        }
        return "返回 " + lines + " 行，首行：" + firstLine;
    }

    private String safeText(String value) {
        return value == null ? "" : value;
    }

    private String safeNumber(Integer value) {
        return value == null ? "?" : String.valueOf(value.intValue());
    }

    private List<String> inferExplicitModifyPaths(String requirement, List<String> targetHints) throws IOException {
        List<String> paths = new ArrayList<String>();
        if (projectRoot == null) {
            return paths;
        }

        Set<String> result = new LinkedHashSet<String>();
        if (targetHints != null) {
            for (String hint : targetHints) {
                collectTargetHintFiles(hint, result);
            }
        }
        Matcher fileMatcher = Pattern.compile("(?i)([A-Za-z0-9_./\\\\-]+\\.[A-Za-z0-9]+)").matcher(requirement);
        while (fileMatcher.find()) {
            collectTargetHintFiles(fileMatcher.group(1), result);
        }

        Matcher suffixMatcher = Pattern.compile("(?i)(?:带|以|所有|全部)?\\.?([A-Za-z0-9]+)\\s*后缀").matcher(requirement);
        while (suffixMatcher.find()) {
            collectFilesWithExtension(projectRoot.getCanonicalFile(), suffixMatcher.group(1).toLowerCase(), result);
        }
        Matcher fileTypeMatcher = Pattern.compile("(?i)所有\\s*\\.?([A-Za-z0-9]+)\\s*(?:文件|文档)").matcher(requirement);
        while (fileTypeMatcher.find()) {
            collectFilesWithExtension(projectRoot.getCanonicalFile(), fileTypeMatcher.group(1).toLowerCase(), result);
        }

        paths.addAll(result);
        return paths;
    }

    private void collectTargetHintFiles(String hint, Set<String> result) throws IOException {
        if (hint == null || hint.trim().length() == 0) {
            return;
        }
        String normalizedHint = ProjectPaths.normalizeRelativePath(projectRoot, hint).trim();
        if (normalizedHint.startsWith("*.")) {
            collectFilesWithExtension(projectRoot.getCanonicalFile(), normalizedHint.substring(2).toLowerCase(), result);
            return;
        }
        if (!normalizedHint.contains("/") && !normalizedHint.contains("\\") && normalizedHint.indexOf('.') < 0
                && normalizedHint.length() <= 12) {
            collectFilesWithExtension(projectRoot.getCanonicalFile(), normalizedHint.toLowerCase(), result);
            return;
        }
        File file = new File(projectRoot.getCanonicalFile(), normalizedHint).getCanonicalFile();
        FileContextReader.ensureInsideRoot(projectRoot.getCanonicalFile(), file);
        if (file.isFile()) {
            result.add(normalizedHint);
        }
    }

    private void collectFilesWithExtension(File directory, String extension, Set<String> result) throws IOException {
        if (directory == null || extension == null || extension.length() == 0) {
            return;
        }
        File[] children = directory.listFiles();
        if (children == null) {
            return;
        }
        String normalizedExtension = extension.startsWith(".") ? extension.substring(1) : extension;
        for (File child : children) {
            String name = child.getName();
            if (child.isDirectory()) {
                if (".svn".equals(name) || ".git".equals(name) || ".idea".equals(name)
                        || "target".equals(name) || "node_modules".equals(name)
                        || "dist".equals(name) || "logs".equals(name)) {
                    continue;
                }
                collectFilesWithExtension(child, normalizedExtension, result);
            } else if (name.toLowerCase().endsWith("." + normalizedExtension)) {
                result.add(projectRoot.getCanonicalFile().toURI().relativize(child.getCanonicalFile().toURI()).getPath());
            }
        }
    }

    private Throwable unwrap(Exception ex) {
        if (ex.getCause() != null) {
            return ex.getCause();
        }
        return ex;
    }

    private void showResponse(AiChangeResponse response) {
        if(!response.getChanges().isEmpty())showCodeWorkspace();
        currentResponse = response;

        DefaultComboBoxModel<AiFileChange> comboBoxModel = new DefaultComboBoxModel<AiFileChange>();
        for (AiFileChange change : response.getChanges()) {
            comboBoxModel.addElement(change);
        }
        changeComboBox.setModel(comboBoxModel);
        applyButton.setEnabled(response.getChanges().size() > 0);
        applyInlineButton.setEnabled(response.getChanges().size() > 0);
        applyAllInlineButton.setEnabled(response.getChanges().size() > 0);
        discardInlineButton.setEnabled(response.getChanges().size() > 0);
        restoreButton.setEnabled(hasRestorableChanges(response.getChanges()));
        showSelectedChange();
        showStructuredResultStatus(response);
    }

    private void showStructuredResultStatus(AiChangeResponse response) {
        if (liveOutputArea == null || response == null) {
            return;
        }
        StringBuilder status = new StringBuilder();
        status.append("已生成修改预览\n\n");
        if (response.getSummary() != null && response.getSummary().trim().length() > 0) {
            status.append(response.getSummary().trim()).append("\n\n");
        }
        status.append("待确认文件：\n");
        for (AiFileChange change : response.getChanges()) {
            status.append("- ").append(change.getPath()).append('\n');
        }
        liveOutputMarkdown = status.toString();
        renderMarkdown(liveOutputArea, liveOutputMarkdown);
        liveOutputArea.setCaretPosition(0);
        selectActivityTab(0);
    }

    private void showSelectedChange() {
        Object item = changeComboBox.getSelectedItem();
        if (item instanceof AiFileChange) {
            AiFileChange change = (AiFileChange) item;
            originalArea.setDiffMode(true);
            originalArea.setSyntaxPath(change.getPath());
            originalArea.setEditable(false);
            setEditorFileLabel(change.isNewFile() ? "AI 新文件预览：" : "AI 修改预览：", change.getPath());
            saveFileButton.setEnabled(false);
            restoreButton.setEnabled(!change.isNewFile());
            renderUnifiedDiff(change.getOriginalContent(), change.getNewContent());
            originalArea.setCaretPosition(0);
        }
    }

    private boolean hasRestorableChanges(List<AiFileChange> changes) {
        for (AiFileChange change : changes) {
            if (!change.isNewFile()) {
                return true;
            }
        }
        return false;
    }

    private void renderUnifiedDiff(String originalContent, String newContent) {
        List<LineDiffRow> rows = new LineDiff().diff(originalContent, newContent);
        StyledDocument document = originalArea.getStyledDocument();
        try {
            document.remove(0, document.getLength());SimpleAttributeSet initialParagraph=new SimpleAttributeSet();StyleConstants.setAlignment(initialParagraph,StyleConstants.ALIGN_LEFT);StyleConstants.setLeftIndent(initialParagraph,0);StyleConstants.setRightIndent(initialParagraph,0);initialParagraph.addAttribute("userBubble",Boolean.FALSE);document.setParagraphAttributes(0,0,initialParagraph,true);
            int lineNumber = 1;
            for (LineDiffRow row : rows) {
                if (row.getType() == LineDiffRow.Type.CHANGE) {
                    document.insertString(document.getLength(), String.format("%5d  - ", lineNumber++)
                            + row.getLeft() + "\n", unifiedDiffStyle(LineDiffRow.Type.DELETE));
                    document.insertString(document.getLength(), String.format("%5d  + ", lineNumber++)
                            + row.getRight() + "\n", unifiedDiffStyle(LineDiffRow.Type.INSERT));
                    continue;
                }
                String prefix = row.getType() == LineDiffRow.Type.DELETE ? "- "
                        : row.getType() == LineDiffRow.Type.INSERT ? "+ " : "  ";
                String value = row.getType() == LineDiffRow.Type.INSERT ? row.getRight() : row.getLeft();
                document.insertString(document.getLength(), String.format("%5d  ", lineNumber++) + prefix
                        + value + "\n", unifiedDiffStyle(row.getType()));
            }
            originalArea.refreshFolds();
        } catch (BadLocationException ignored) {
            originalArea.setText("");
        }
    }

    private SimpleAttributeSet unifiedDiffStyle(LineDiffRow.Type type) {
        SimpleAttributeSet attributes = new SimpleAttributeSet();
        StyleConstants.setFontFamily(attributes, Font.MONOSPACED);
        StyleConstants.setFontSize(attributes, UIScale.scale(13));
        if (type == LineDiffRow.Type.DELETE) {
            StyleConstants.setBackground(attributes, new Color(255, 230, 230));
            StyleConstants.setForeground(attributes, new Color(153, 27, 27));
        } else if (type == LineDiffRow.Type.INSERT) {
            StyleConstants.setBackground(attributes, new Color(229, 247, 229));
            StyleConstants.setForeground(attributes, new Color(22, 101, 52));
        } else {
            StyleConstants.setForeground(attributes, new Color(31, 41, 55));
        }
        return attributes;
    }

    private void showSelectedFilePreview() {
        TreePath path = fileTree.getSelectionPath();
        if (path == null || currentResponse != null) {
            return;
        }
        Object component = path.getLastPathComponent();
        if (!(component instanceof DefaultMutableTreeNode)) {
            return;
        }
        Object userObject = ((DefaultMutableTreeNode) component).getUserObject();
        if (!(userObject instanceof FileNode)) {
            return;
        }
        FileNode fileNode = (FileNode) userObject;
        if (!fileNode.isDirectory()) {
            try {
                if (!ProjectFileTypes.isEditableTextFile(fileNode.getFile())) {
                    currentEditableFile = null;
                    originalArea.setDiffMode(false);originalArea.setSyntaxPath("");
                    originalArea.setText(ProjectFileTypes.isReadOnlyContextFile(fileNode.getFile())
                            ? readOnlyAttachmentPreview(fileNode)
                            : fileNode.getRelativePath() + "\n\n文件大小：" + fileNode.getFile().length()
                            + " 字节\n此格式暂不支持内置编辑，可右键选择打开方式。");
                    originalArea.setEditable(false);
                    originalArea.setCaretPosition(0);
                    setEditorFileLabel("只读附件：", fileNode.getRelativePath());
                    saveFileButton.setEnabled(false);
                    applyInlineButton.setEnabled(false);
                    applyAllInlineButton.setEnabled(false);
                    discardInlineButton.setEnabled(false);
                    applyButton.setEnabled(false);
                    restoreButton.setEnabled(false);
                    setStatus("正在预览只读附件：" + fileNode.getRelativePath());
                    return;
                }
                showCodeWorkspace();
                EditableFile editableFile = projectFileService.readEditableFile(projectRoot, fileNode.getFile(), config.getMaxFileBytes());
                currentEditableFile = editableFile;
                TextEditingActions.discardUndoHistory(originalArea);
                currentResponse = null;
                changeComboBox.setModel(new DefaultComboBoxModel<AiFileChange>());

                originalArea.setDiffMode(false);
                originalArea.setSyntaxPath(editableFile.getRelativePath());
                originalArea.setText(editableFile.getContent());
                originalArea.setEditable(true);
                originalArea.setCaretPosition(0);
                setEditorFileLabel("当前文件：", editableFile.getRelativePath());
                saveFileButton.setEnabled(true);
                applyInlineButton.setEnabled(false);
                applyAllInlineButton.setEnabled(false);
                discardInlineButton.setEnabled(false);
                applyButton.setEnabled(false);
                restoreButton.setEnabled(false);
                setStatus("正在预览：" + editableFile.getRelativePath());
            } catch (Exception ex) {
                currentEditableFile = null;
                originalArea.setText(fileNode.getRelativePath() + "\n\n" + ex.getMessage());
                saveFileButton.setEnabled(false);
            }
        }
    }

    private void openFileEditor(TreePath path) {
        Object component = path.getLastPathComponent();
        if (!(component instanceof DefaultMutableTreeNode)) {
            return;
        }
        Object userObject = ((DefaultMutableTreeNode) component).getUserObject();
        if (!(userObject instanceof FileNode)) {
            return;
        }
        FileNode fileNode = (FileNode) userObject;
        if (fileNode.isDirectory()) {
            return;
        }
        if(OfficePreviewPanel.supports(fileNode.getFile())){openOfficePreview(fileNode.getFile(),true);return;}
        try {
            if (!ProjectFileTypes.isEditableTextFile(fileNode.getFile())) {
                JOptionPane.showMessageDialog(applicationHost, "此格式暂不支持内置编辑，请右键选择打开方式。");
                return;
            }
            showCodeWorkspace();
                EditableFile editableFile = projectFileService.readEditableFile(projectRoot, fileNode.getFile(), config.getMaxFileBytes());
            FileEditorDialog dialog = new FileEditorDialog(this, projectFileService, projectRoot, editableFile);
            dialog.setVisible(true);
            auditLogger.log("file_editor_opened", "path=" + editableFile.getRelativePath());
        } catch (Exception ex) {
            showError("打开文件失败", ex);
        }
    }

    private String contextConversationKey(boolean database) {
        if (!database) return workspaceKey();
        return currentDatabaseConversation == null ? null : DATABASE_CONVERSATION_SCOPE + "/" + currentDatabaseConversation.getId();
    }

    private OpenAiCompatibleClient contextClient(AppConfig requestConfig, boolean database) {
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(requestConfig);
        String key = contextConversationKey(database);
        client.setContextUsageListener(usage -> SwingUtilities.invokeLater(() -> {
            if (key != null && key.equals(contextConversationKey(database))) {
                contextUsage.put(key, usage);
                refreshContextIndicator(database);
            }
        }));
        return client;
    }

    private ContextUsageButton createContextButton(boolean database) {
        ContextUsageButton button = new ContextUsageButton();
        if (database) databaseContextButton = button;
        else codingContextButton = button;
        button.addActionListener(e -> showContextUsage(button, database));
        return button;
    }

    private void refreshContextIndicator(boolean database) {
        ContextUsageButton button = database ? databaseContextButton : codingContextButton;
        if (button == null) return;
        RequestContextManager.Usage usage = contextUsage.get(contextConversationKey(database));
        if (usage == null) {
            String history = database ? databaseConversationSummary : conversationSummary;
            List<ConversationMessage> messages = database ? databaseConversationMessages : conversationMessages;
            if (!messages.isEmpty()) history = contextSummary(history, messages, contextCheckpoint(database), database);
            usage = RequestContextManager.Usage.estimate(config, history, "");
        }
        button.setUsage(usage);
    }

    private void showContextUsage(ContextUsageButton button, boolean database) {
        String key = contextConversationKey(database);
        String history = database ? buildDatabaseConversationContext() : buildConversationContext();
        JTextArea editor = database ? databaseRequirementArea : requirementArea;
        String draft = editor == null ? "" : editor.getText();
        RequestContextManager.Usage usage = contextUsage.get(key);
        if (usage == null) usage = RequestContextManager.Usage.estimate(config, history, draft);
        button.setUsage(usage);
        JPopupMenu popup = new JPopupMenu();
        JButton compact = new JButton("压缩上下文");
        compact.setAlignmentX(Component.LEFT_ALIGNMENT);
        List<ConversationMessage> messages = database ? databaseConversationMessages : conversationMessages;
        compact.setEnabled(key != null && !compactingContexts.contains(key) && messages.size() > 2 && (currentWorker == null || currentWorker.isDone()));
        compact.addActionListener(e -> {
            popup.setVisible(false);
            compactConversationContext(database);
        });
        popup.add(new ContextUsagePanel(usage, RequestContextManager.estimatedTextTokens(history),
                RequestContextManager.estimatedTextTokens(draft), compact));
        Dimension size = popup.getPreferredSize();
        popup.show(button, Math.min(0, button.getWidth() - size.width), -size.height);
    }

    private void compactConversationContext(boolean database) {
        String key = contextConversationKey(database);
        if (key == null || (currentWorker != null && !currentWorker.isDone())) return;
        List<ConversationMessage> messages = database ? databaseConversationMessages : conversationMessages;
        if (messages.size() <= 2) return;
        String projectId = database ? DATABASE_CONVERSATION_SCOPE : currentProject.getId();
        String conversationId = database ? currentDatabaseConversation.getId() : currentConversation.getId();
        long priorCheckpoint = contextCheckpoint(database);
        long checkpoint = messages.get(messages.size() - 2).getTimestamp();
        if (checkpoint <= priorCheckpoint || !compactingContexts.add(key)) return;
        StringBuilder history = new StringBuilder(compactedContext(database));
        for (int i = Math.max(0, messages.size() - 30); i < messages.size() - 2; i++) {
            ConversationMessage message = messages.get(i);
            if (message.getTimestamp() < priorCheckpoint) continue;
            history.append('\n').append("user".equals(message.getRole()) ? "[用户] " : "[助手] ")
                    .append(oneLine(message.getContent(), 600));
            if (!message.getSelectedPaths().isEmpty()) history.append(" 参考：").append(compactReferencePaths(message.getSelectedPaths()));
            if (!message.getChangedPaths().isEmpty()) history.append(" 修改：").append(compactReferencePaths(message.getChangedPaths()));
        }
        String original = history.toString().trim();
        AppConfig requestConfig = config;
        setStatus("正在用模型压缩旧对话…");
        new SwingWorker<String, Void>() {
            private boolean localFallback;

            @Override protected String doInBackground() throws Exception {
                try {
                    return new OpenAiCompatibleClient(requestConfig).summarizeConversationHistory(original);
                } catch (IOException | RuntimeException ex) {
                    localFallback = true;
                    return RequestContextManager.summarize(original, 950);
                }
            }

            @Override protected void done() {
                compactingContexts.remove(key);
                if (!key.equals(contextConversationKey(database))) return;
                List<ConversationMessage> current = database ? databaseConversationMessages : conversationMessages;
                if (current != messages) return;
                try {
                    String summary = get();
                    projectStore.saveContextCheckpoint(projectId, conversationId, checkpoint, summary);
                    contextCheckpoints.put(key, checkpoint);
                    compactedContexts.put(key, summary);
                    contextUsage.remove(key);
                    refreshContextIndicator(database);
                    setStatus(localFallback ? "模型摘要不可用，已用本地摘录压缩旧对话。" : "旧对话已由模型归纳。");
                    ContextUsageButton button = database ? databaseContextButton : codingContextButton;
                    if (button != null && button.isShowing() && visibleWorkspace == MainFrame.this) showContextUsage(button, database);
                } catch (Exception ex) {
                    setStatus("压缩上下文失败：" + unwrap(ex).getMessage());
                }
            }
        }.execute();
    }

    private String compactedContext(boolean database) {
        String key = contextConversationKey(database);
        if (key == null) return "";
        String projectId = database ? DATABASE_CONVERSATION_SCOPE : currentProject.getId();
        String conversationId = database ? currentDatabaseConversation.getId() : currentConversation.getId();
        return compactedContexts.computeIfAbsent(key, ignored -> projectStore.loadCompactedContext(projectId, conversationId));
    }

    private long contextCheckpoint(boolean database) {
        String key = contextConversationKey(database);
        if (key == null) return 0;
        String projectId = database ? DATABASE_CONVERSATION_SCOPE : currentProject.getId();
        String conversationId = database ? currentDatabaseConversation.getId() : currentConversation.getId();
        return contextCheckpoints.computeIfAbsent(key, ignored -> projectStore.loadContextCheckpoint(projectId, conversationId));
    }

    private int historyStart(List<ConversationMessage> messages, long checkpoint) {
        int start = Math.max(0, messages.size() - 8);
        while (start < messages.size() - 2 && messages.get(start).getTimestamp() < checkpoint) start++;
        return start;
    }

    private String contextSummary(String summary, List<ConversationMessage> messages, long checkpoint, boolean database) {
        if (checkpoint > 0) {
            String compacted = compactedContext(database);
            if (!compacted.isEmpty()) {
                int end = Math.max(0, messages.size() - 8);
                StringBuilder additions = new StringBuilder();
                for (int i = Math.max(0, end - 12); i < end; i++) {
                    ConversationMessage item = messages.get(i);
                    if (item.getTimestamp() < checkpoint) continue;
                    additions.append("\n").append("user".equals(item.getRole()) ? "[用户] " : "[助手] ")
                            .append(oneLine(item.getContent(), 180));
                }
                return compacted + additions;
            }
        }
        if (checkpoint > 0 && messages.get(Math.max(0, messages.size() - 20)).getTimestamp() < checkpoint) {
            return RequestContextManager.summarize(summary, 1100);
        }
        return summary;
    }

    private static final String MANAGE_MODELS = "管理模型历史…";
    private static final String NO_MODEL_SELECTED = "未配置模型";
    private final List<JComboBox<Object>> modelSelectors = new ArrayList<>();
    private boolean refreshingModelSelectors;

    static void showDesktopMascot() {
        showDesktopMascot(null);
    }

    static void previewMascotDrag(java.awt.Point corner, long time) {
        if (visibleWorkspace != null) DesktopMascot.previewDrag(() -> visibleWorkspace.config, corner, time);
    }

    static JCheckBoxMenuItem mascotThinkingMenuItem() {
        return visibleWorkspace == null ? null
                : DesktopMascot.thinkingMenuItem(() -> visibleWorkspace.config);
    }

    static void openMascotChat() {
        if (visibleWorkspace != null) DesktopMascot.open(() -> visibleWorkspace.config);
    }

    static void showDesktopMascot(java.awt.Point location) {
        if (visibleWorkspace != null) DesktopMascot.show(() -> visibleWorkspace.config, location);
    }

    private void addModelSelector(JPanel buttons) {
        JComboBox<Object> models = new JComboBox<>();
        models.getAccessibleContext().setAccessibleName("模型");
        models.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                                                                     int index, boolean selected, boolean focused) {
                Object label = index < 0 && value instanceof ModelConnectionHistory.Entry
                        ? ((ModelConnectionHistory.Entry) value).getModel() : value;
                return super.getListCellRendererComponent(list, label, index, selected, focused);
            }
        });
        models.addActionListener(event -> {
            if (refreshingModelSelectors) return;
            Object selected = models.getSelectedItem();
            if (MANAGE_MODELS.equals(selected)) {
                refreshModelSelectors();
                SwingUtilities.invokeLater(this::manageModelHistory);
            } else if (selected instanceof ModelConnectionHistory.Entry) {
                switchModel((ModelConnectionHistory.Entry) selected);
            }
        });
        modelSelectors.add(models);
        refreshModelSelectors();
        buttons.add(models);
    }

    private List<ModelConnectionHistory.Entry> modelHistoryEntries() throws IOException {
        List<ModelConnectionHistory.Entry> entries = ModelConnectionHistory.load();
        ModelConnectionHistory.Entry current = ModelConnectionHistory.current(config);
        if (current != null && !entries.contains(current)) entries.add(0, current);
        return entries;
    }

    private void refreshModelSelectors() {
        List<ModelConnectionHistory.Entry> entries;
        try {
            entries = modelHistoryEntries();
        } catch (IOException ex) {
            ModelConnectionHistory.Entry current = ModelConnectionHistory.current(config);
            entries = new ArrayList<>();
            if (current != null) entries.add(current);
        }
        Object current = NO_MODEL_SELECTED;
        for (ModelConnectionHistory.Entry entry : entries) {
            if (entry.matches(config)) {
                current = entry;
                break;
            }
        }
        refreshingModelSelectors = true;
        try {
            for (JComboBox<Object> selector : modelSelectors) {
                DefaultComboBoxModel<Object> options = new DefaultComboBoxModel<>();
                if (NO_MODEL_SELECTED.equals(current)) options.addElement(current);
                for (ModelConnectionHistory.Entry entry : entries) options.addElement(entry);
                options.addElement(MANAGE_MODELS);
                options.setSelectedItem(current);
                selector.setModel(options);
                selector.setToolTipText(current.toString());
                int padding = uiDimension(35, 32).width;
                int width = selector.getFontMetrics(selector.getFont()).stringWidth(config.getModel()) + padding;
                selector.setPreferredSize(uiDimension(112, 32));
                int preferredWidth = Math.max(selector.getPreferredSize().width, Math.min(uiDimension(300, 32).width, width));
                selector.setPreferredSize(new Dimension(preferredWidth, selector.getPreferredSize().height));
            }
        } finally {
            refreshingModelSelectors = false;
        }
    }

    private void saveSharedModelConfig(AppConfig updated) throws IOException {
        updated.save();
        java.util.Set<MainFrame> workspaces = new java.util.LinkedHashSet<>(conversationWorkspaces.values());
        workspaces.add(this);
        for (MainFrame workspace : workspaces) {
            workspace.config = updated;
            workspace.refreshModelSelectors();
            workspace.syncThinkingCheckboxes();
        }
    }

    private void switchModel(ModelConnectionHistory.Entry entry) {
        if (entry.matches(config)) return;
        try {
            if (anyConversationRunning()) {
                setStatus("请先结束正在执行的任务，再切换模型。");
                return;
            }
            saveSharedModelConfig(entry.applyTo(config));
            setStatus("已切换模型：" + config.getModel());
        } catch (IOException ex) {
            showError("切换模型失败", ex);
        } finally {
            refreshModelSelectors();
        }
    }

    private void manageModelHistory() {
        try {
            List<ModelConnectionHistory.Entry> entries = modelHistoryEntries();
            if (entries.isEmpty()) {
                JOptionPane.showMessageDialog(applicationHost, "暂无模型记录。可在模型设置中添加连接。");
                return;
            }
            JList<ModelConnectionHistory.Entry> list = new JList<>(entries.toArray(new ModelConnectionHistory.Entry[0]));
            list.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
            list.setSelectedIndex(0);
            JScrollPane scroll = new JScrollPane(list);
            scroll.setPreferredSize(uiDimension(480, 210));
            int result = JOptionPane.showOptionDialog(applicationHost, scroll, "模型历史",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                    new String[]{"删除选中记录", "关闭"}, "关闭");
            ModelConnectionHistory.Entry selected = list.getSelectedValue();
            if (result != 0 || selected == null) return;
            boolean active = selected.matches(config);
            if (active && anyConversationRunning()) {
                setStatus("请先结束正在执行的任务，再删除当前模型。");
                return;
            }
            entries.remove(selected);
            String note = !active ? "" : entries.isEmpty()
                    ? "\n删除后请到模型设置中重新添加连接。" : "\n删除后会切换到列表中的下一条可用记录。";
            if (JOptionPane.showConfirmDialog(applicationHost, "删除 " + selected + "？" + note,
                    "删除模型记录", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            if (active) {
                AppConfig replacement = entries.isEmpty()
                        ? config.withModelConnection("", "", "") : entries.get(0).applyTo(config);
                saveSharedModelConfig(replacement);
            }
            ModelConnectionHistory.remove(selected);
            java.util.Set<MainFrame> workspaces = new java.util.LinkedHashSet<>(conversationWorkspaces.values());
            workspaces.add(this);
            for (MainFrame workspace : workspaces) workspace.refreshModelSelectors();
            setStatus("已删除模型记录");
        } catch (IOException ex) {
            showError("管理模型历史失败", ex);
        }
    }
    private void openOfficePreview(File file,boolean explicit){
        if(officePreview==null)return;
        officePreview.setProjectRoot(projectRoot);
        officePreview.open(file);
        if(explicit||!previewDismissed){previewDismissed=false;setOfficeVisible(true);}
    }
    private static String taskLabel(String status) {
        switch (status) {
            case "running": return "处理中";
            case "completed": return "已完成";
            case "cancelled": return "已停止";
            case "failed": return "处理失败";
            case "pending": return "等待处理";
            default: return status;
        }
    }

    private void showCodeWorkspace(){if(workspaceVerticalSplitPane!=null&&!workspaceVerticalSplitPane.getTopComponent().isVisible()){workspaceVerticalSplitPane.getTopComponent().setVisible(true);workspaceVerticalSplitPane.setDividerSize(6);workspaceVerticalSplitPane.setDividerLocation(.32);workspaceVerticalSplitPane.revalidate();}}
    private JButton draftProjectButton;

    private JButton createDraftProjectButton() {
        JButton button = new JButton("", new SidebarIcon(1)) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D)graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(new Color(85, 103, 128));
                    g.setStroke(new java.awt.BasicStroke(UIScale.scale(1.35f),
                            java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                    int x = getWidth() - UIScale.scale(14), y = getHeight() / 2, spread = UIScale.scale(3);
                    g.drawPolyline(new int[]{x - spread, x, x + spread},
                            new int[]{y - 1, y + spread - 1, y - 1}, 3);
                } finally {
                    g.dispose();
                }
            }
        };
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        draftProjectButton = button;
        button.putClientProperty("JButton.buttonType", "borderless");
        button.setHorizontalAlignment(javax.swing.SwingConstants.LEADING);
        button.setIconTextGap(UIScale.scale(7));
        button.setMargin(new Insets(2, 5, 2, 19));
        button.setForeground(new Color(69, 89, 115));
        updateDraftProjectButton();
        button.addActionListener(e -> {
            JPopupMenu projects = new JPopupMenu();
            ButtonGroup choices = new ButtonGroup();
            addDraftProjectOption(projects, choices, null);
            List<ProjectRecord> existing = projectStore.loadProjects();
            boolean hasProjects = existing.stream().anyMatch(project -> !projectStore.isRecentProject(project));
            if (hasProjects) projects.addSeparator();
            for (ProjectRecord project : existing) {
                if (!projectStore.isRecentProject(project)) addDraftProjectOption(projects, choices, project);
            }
            projects.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(210, 220, 234), 1, true),
                    BorderFactory.createEmptyBorder(UIScale.scale(4), UIScale.scale(3),
                            UIScale.scale(4), UIScale.scale(3))));
            Dimension menuSize = projects.getPreferredSize();
            projects.setPopupSize(Math.max(button.getWidth(), Math.max(UIScale.scale(148), menuSize.width)), menuSize.height);
            projects.show(button, 0, button.getHeight() + UIScale.scale(3));
        });
        return button;
    }

    private void updateDraftProjectButton() {
        if (draftProjectButton == null) return;
        ProjectRecord project = currentProject;
        boolean unassigned = project == null || projectStore.isRecentProject(project);
        String name = unassigned ? "不选择项目" : project.getName();
        draftProjectButton.setText(oneLine(name, 22));
        draftProjectButton.setToolTipText(unassigned ? "新对话会保存在最近" : project.getPath());
        draftProjectButton.getAccessibleContext().setAccessibleName("选择项目 · " + name);
        draftProjectButton.setVisible(currentConversation == null);
    }

    private void addDraftProjectOption(JPopupMenu menu, ButtonGroup choices, ProjectRecord project) {
        boolean selected = project == null ? currentProject == null || projectStore.isRecentProject(currentProject)
                : currentProject != null && currentProject.getId().equals(project.getId());
        JRadioButtonMenuItem item = new JRadioButtonMenuItem(
                project == null ? "不选择项目" : project.getName(), selected);
        if (project != null) item.setToolTipText(project.getPath());
        item.addActionListener(e -> {
            if (!selected && currentConversation == null) changeDraftProject(project);
        });
        choices.add(item);
        menu.add(item);
    }

    private void changeDraftProject(ProjectRecord project) {
        if (codingAttachments.isImporting()) {
            setStatus("请等附件导入完成，再切换项目。");
            return;
        }
        if (project != null && !new File(project.getPath()).isDirectory()) {
            showError("切换项目失败", new IOException("项目绑定的本地目录不存在。"));
            return;
        }
        String draft = requirementArea.getText();
        startConversationIn(project, workspaceMode);
        MainFrame target = visibleWorkspace;
        if (target != null && target != this && target.currentConversation == null) {
            target.requirementArea.setText(draft);
            target.codingAttachments.restore(target.codingAttachments.getScope(), codingAttachments.takeForSend());
            requirementArea.setText("");
        }
    }

    static void renameSidebarProject(ProjectStore store, ProjectRecord project, String alias) throws IOException {
        store.renameProject(project.getId(), alias);
        String name = alias.trim().isEmpty() ? new File(project.getPath()).getName() : alias.trim();
        project.setName(name);
        Set<MainFrame> views = new HashSet<>(conversationWorkspaces.values());
        if (visibleWorkspace != null) views.add(visibleWorkspace);
        for (MainFrame view : views) {
            if (view.currentProject != null && project.getId().equals(view.currentProject.getId())) {
                view.currentProject.setName(name);
                view.updateDraftProjectButton();
            }
        }
    }

    private JComponent resizableComposer(java.awt.Component timeline,JPanel input,boolean database){
        ComposerWorkspace workspace=new ComposerWorkspace(timeline,input,
                database?databaseRequirementArea:requirementArea,
                ()->database?databaseConversationMessages.isEmpty():conversationMessages.isEmpty());
        if (!database) workspace.setDraftProjectSelector(createDraftProjectButton());
        workspace.setWelcomeActions(()->database?"database":workspaceMode,mode->{
            if("database".equals(mode))showDatabaseWorkspace();
            else switchAssistantMode(mode);
        });
        return workspace;
    }
    private void refreshComposerLayouts(Component component){for(Component parent=component;parent!=null;parent=parent.getParent())if(parent instanceof ComposerWorkspace){((ComposerWorkspace)parent).refresh();break;}}

    private void setOfficeVisible(boolean visible){
        officeContainer.setVisible(visible);officeSplit.setDividerSize(visible?6:0);
        if(visible)officeSplit.setDividerLocation(.62);
        if(workspaceVerticalSplitPane!=null){boolean showCode=!visible&&(currentEditableFile!=null||(currentResponse!=null&&!currentResponse.getChanges().isEmpty()));workspaceVerticalSplitPane.getTopComponent().setVisible(showCode);workspaceVerticalSplitPane.setDividerSize(showCode?6:0);if(showCode)workspaceVerticalSplitPane.setDividerLocation(.32);}
        officeSplit.revalidate();
    }

    private String readOnlyAttachmentPreview(FileNode fileNode) {
        StringBuilder builder = new StringBuilder();
        builder.append(fileNode.getRelativePath()).append("\n\n");
        builder.append("这是只读上下文附件，可以勾选后发送给 AI 作为参考。\n");
        builder.append("为避免损坏二进制/文档文件，内置编辑器不会直接保存此类文件。\n");
        if (ProjectFileTypes.isImage(fileNode.getFile())) {
            builder.append("勾选后发送消息，图片将以 Base64 视觉附件直接发送到已配置的模型服务。\n");
            builder.append("需要模型和接口支持图片输入；不使用 OCR，也不会自动降级成文件名。\n");
        } else if (ProjectFileTypes.isDocx(fileNode.getFile())) {
            builder.append("DOCX 会尽量抽取正文文本作为上下文。\n");
        } else if (ProjectFileTypes.isPdf(fileNode.getFile())) {
            builder.append("PDF 会尽量抽取正文文本；聊天模式使用视觉模型时，还会发送前几页渲染图。\n");
        }
        return builder.toString();
    }

    private void applyChanges() {
        if (currentResponse == null || currentResponse.getChanges().isEmpty()) {
            return;
        }
        int newFileCount = countNewFiles(currentResponse.getChanges());
        int existingFileCount = currentResponse.getChanges().size() - newFileCount;
        int option = JOptionPane.showConfirmDialog(applicationHost,
                "将写入 " + currentResponse.getChanges().size() + " 个文件"
                        + (existingFileCount > 0 ? "，其中 " + existingFileCount + " 个已有文件会先备份" : "")
                        + (newFileCount > 0 ? "，新建 " + newFileCount + " 个文件" : "")
                        + "。是否继续？",
                "确认写入", JOptionPane.YES_NO_OPTION);
        if (option != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            for (AiFileChange change : currentResponse.getChanges()) {
                if (!confirmNewFileConflict(change)) return;
            }
            backupService.applyChanges(currentResponse.getChanges());
            setStatus("写入完成，请回到 IDEA 查看本地修改。");
            auditLogger.log("changes_applied", "count=" + currentResponse.getChanges().size()
                    + " paths=" + changePaths(currentResponse.getChanges()));
            markLastAssistantApplied();
            clearAiResult();
            originalArea.setEditable(currentEditableFile != null);
            refreshProject();
            setStatus("写入完成，请回到 IDEA 查看本地修改。");
            JOptionPane.showMessageDialog(applicationHost, "写入完成。请回到 IDEA 查看 Local Changes。");
        } catch (Exception ex) {
            showError("写入失败", ex);
        }
    }

    private void applyCurrentChange() {
        AiFileChange change = selectedChange();
        if (change == null) {
            return;
        }
        int option = JOptionPane.showConfirmDialog(applicationHost,
                "将写入当前文件：" + change.getPath()
                        + (change.isNewFile() ? "（新建文件）" : "（写入前会自动备份）")
                        + "。是否继续？",
                "应用当前", JOptionPane.YES_NO_OPTION);
        if (option != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            if (!confirmNewFileConflict(change)) return;
            backupService.applyChange(change);
            auditLogger.log("change_applied", "path=" + change.getPath());
            removeAppliedChange(change);
            refreshProject();
            setStatus("已应用当前文件：" + change.getPath());
            JOptionPane.showMessageDialog(applicationHost, "当前文件已写入。请回到 IDEA 查看 Local Changes。");
        } catch (Exception ex) {
            showError("写入当前文件失败", ex);
        }
    }

    private boolean confirmNewFileConflict(AiFileChange change) throws IOException {
        File target = change.getTargetFile();
        if (!change.isNewFile() || target == null || !target.isFile() || target.length() == 0) return true;
        EditableFile existing = projectFileService.readEditableFile(projectRoot, target, config.getMaxFileBytes());
        if (existing.getContent().equals(change.getNewContent())) return true;
        if (JOptionPane.showConfirmDialog(applicationHost, "目标文件已经存在：" + change.getPath()
                + "\n是否备份已有文件，并用当前预览内容替换？\n选择否将保留文件和预览。",
                "确认已有文件冲突", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return false;
        change.setOriginalContent(existing.getContent());
        change.setCharsetName(existing.getCharsetName());
        change.setUtf8Bom(existing.hasUtf8Bom());
        change.setNewFile(false);
        return true;
    }

    private AiFileChange selectedChange() {
        Object item = changeComboBox.getSelectedItem();
        return item instanceof AiFileChange ? (AiFileChange) item : null;
    }

    private void removeAppliedChange(AiFileChange appliedChange) {
        if (currentResponse == null || appliedChange == null) {
            return;
        }
        currentResponse.getChanges().remove(appliedChange);
        if (currentResponse.getChanges().isEmpty()) {
            markLastAssistantApplied();
            clearAiResult();
            originalArea.setEditable(currentEditableFile != null);
            return;
        }
        DefaultComboBoxModel<AiFileChange> comboBoxModel = new DefaultComboBoxModel<AiFileChange>();
        for (AiFileChange change : currentResponse.getChanges()) {
            comboBoxModel.addElement(change);
        }
        changeComboBox.setModel(comboBoxModel);
        applyButton.setEnabled(true);
        applyInlineButton.setEnabled(true);
        applyAllInlineButton.setEnabled(true);
        discardInlineButton.setEnabled(true);
        restoreButton.setEnabled(hasRestorableChanges(currentResponse.getChanges()));
        showSelectedChange();
    }

    private int countNewFiles(List<AiFileChange> changes) {
        int count = 0;
        for (AiFileChange change : changes) {
            if (change.isNewFile()) {
                count++;
            }
        }
        return count;
    }

    private void saveCurrentFile() {
        if (currentEditableFile == null) {
            JOptionPane.showMessageDialog(applicationHost, "请先在左侧选择一个文件。");
            return;
        }
        try {
            projectFileService.saveEditableFile(projectRoot, currentEditableFile, originalArea.getSourceText());
            TextEditingActions.discardUndoHistory(originalArea);
            setStatus("已保存：" + currentEditableFile.getRelativePath());
            auditLogger.log("file_saved", "path=" + currentEditableFile.getRelativePath());
        } catch (Exception ex) {
            showError("保存文件失败", ex);
        }
    }

    private void discardCurrentResponse() {
        clearAiResult();
        if (currentEditableFile != null) {
            try {
                EditableFile editableFile = projectFileService.readEditableFile(projectRoot,
                        currentEditableFile.getFile(), config.getMaxFileBytes());
                currentEditableFile = editableFile;
                TextEditingActions.discardUndoHistory(originalArea);
                originalArea.setText(editableFile.getContent());
                originalArea.setEditable(true);
                originalArea.setCaretPosition(0);
                setEditorFileLabel("当前文件：", editableFile.getRelativePath());
                saveFileButton.setEnabled(true);
            } catch (Exception ex) {
                showError("重新加载文件失败", ex);
            }
        }
        setStatus("已放弃当前 AI 修改。");
    }

    private void restoreCurrentBackup() {
        Object item = changeComboBox.getSelectedItem();
        if (!(item instanceof AiFileChange)) {
            return;
        }

        AiFileChange change = (AiFileChange) item;
        if (change.isNewFile()) {
            JOptionPane.showMessageDialog(applicationHost, "新建文件没有可恢复的旧备份。");
            return;
        }
        int option = JOptionPane.showConfirmDialog(applicationHost,
                "将恢复当前文件最近一次 .ai 备份：" + change.getPath() + "。是否继续？",
                "恢复备份", JOptionPane.YES_NO_OPTION);
        if (option != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            File backup = backupService.restoreLatestBackup(change);
            setStatus("已恢复备份：" + backup.getName());
            auditLogger.log("backup_restored", "path=" + change.getPath() + " backup=" + backup.getName());
            JOptionPane.showMessageDialog(applicationHost, "已恢复备份：" + backup.getName());
        } catch (Exception ex) {
            showError("恢复备份失败", ex);
        }
    }

    private void clearResult() {
        clearAiResult();
        currentEditableFile = null;
        editorFileLabel.setText("未选择文件");
        editorFileLabel.setToolTipText(null);
        originalArea.setText("");
        originalArea.setEditable(true);
        saveFileButton.setEnabled(false);
    }

    private void setEditorFileLabel(String prefix, String path) {
        String safePrefix = prefix == null ? "" : prefix;
        String safePath = path == null ? "" : path;
        String full = safePrefix + safePath;
        editorFileLabel.setText(safePrefix + abbreviateEditorPath(safePath, 30));
        editorFileLabel.setToolTipText(full);
    }

    private String abbreviateEditorPath(String path, int maxLength) {
        if (path == null || path.length() <= maxLength) {
            return path == null ? "" : path;
        }
        int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        String fileName = slash < 0 ? path : path.substring(slash + 1);
        if (fileName.length() >= maxLength - 3) {
            return "..." + fileName.substring(fileName.length() - (maxLength - 3));
        }
        int prefixLength = Math.max(1, maxLength - fileName.length() - 4);
        return path.substring(0, prefixLength) + ".../" + fileName;
    }

    private void clearAiResult() {
        currentResponse = null;
        lastSelectedFiles = new ArrayList<SelectedFile>();

        changeComboBox.setModel(new DefaultComboBoxModel<AiFileChange>());
        applyButton.setEnabled(false);
        applyInlineButton.setEnabled(false);
        applyAllInlineButton.setEnabled(false);
        discardInlineButton.setEnabled(false);
        restoreButton.setEnabled(false);
    }

    private void setBusy(boolean busy, String message) {
        if(!busy&&currentWorker!=null&&!currentWorker.isDone())busy=true;
        if(!busy&&currentWorker!=null&&currentWorker.isDone()&&currentConversation!=null&&visibleWorkspace!=this)unreadConversations.add(currentConversation.getId());

        codingAttachments.setBusy(busy);
        databaseAttachments.setBusy(busy);
        if (codingThinkingBox != null) codingThinkingBox.setEnabled(!busy);
        if (databaseThinkingBox != null) databaseThinkingBox.setEnabled(!busy);
        if (busy) {
            startBusyAnimation();
        } else {
            stopBusyAnimation();
        }
        newFolderButton.setEnabled(!busy && projectRoot != null);
        newFileButton.setEnabled(!busy && projectRoot != null);
        refreshButton.setEnabled(!busy && projectRoot != null);
        attachmentButton.setEnabled(!busy && projectRoot != null);
        messageAttachmentButton.setEnabled(!busy && projectRoot != null);
        conversationListButton.setEnabled(!busy && currentProject != null);
        applyButton.setEnabled(!busy && currentResponse != null && currentResponse.getChanges().size() > 0);
        applyInlineButton.setEnabled(!busy && currentResponse != null && currentResponse.getChanges().size() > 0);
        applyAllInlineButton.setEnabled(!busy && currentResponse != null && currentResponse.getChanges().size() > 0);
        discardInlineButton.setEnabled(!busy && currentResponse != null && currentResponse.getChanges().size() > 0);
        restoreButton.setEnabled(!busy && currentResponse != null && hasRestorableChanges(currentResponse.getChanges()));
        if (message != null) {
            setStatus(message);
        }
    }

    private void startBusyAnimation() {
        if (busyTimer == null) {
            busyTimer = new javax.swing.Timer(500, new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    busyTimerTicks++;
                    if (sendButton != null) {
                        sendButton.setText("中断");
                    }
                    if (databaseSendButton != null) {
                        databaseSendButton.setText("中断");
                    }
                    if (generateButton != null) {
                        generateButton.setText("中断");
                    }
                }
            });
        }
        busyTimerTicks = 0;
        if (sendButton != null) {
            sendButton.setText("中断");
            sendButton.setEnabled(true);
            sendButton.setBackground(INTERRUPT_COLOR);
            sendButton.setForeground(Color.WHITE);
        }
        if (databaseSendButton != null) {
            databaseSendButton.setText("中断");
            databaseSendButton.setEnabled(true);
            databaseSendButton.setBackground(INTERRUPT_COLOR);
            databaseSendButton.setForeground(Color.WHITE);
        }
        if (generateButton != null) {
            generateButton.setText("中断");
            generateButton.setEnabled(true);
            generateButton.setBackground(INTERRUPT_COLOR);
            generateButton.setForeground(Color.WHITE);
        }
        busyTimer.start();
    }

    private void stopBusyAnimation() {
        if (busyTimer != null) {
            busyTimer.stop();
        }
        if (sendButton != null) {
            sendButton.setText("发送");
            sendButton.setEnabled(projectRoot != null);
            stylePrimaryButton(sendButton);
        }
        if (databaseSendButton != null) {
            databaseSendButton.setText("发送");
            databaseSendButton.setEnabled(true);
            stylePrimaryButton(databaseSendButton);
        }
        if (generateButton != null) {
            generateButton.setText("发送需求");
            generateButton.setEnabled(projectRoot != null);
            generateButton.setBackground(null);
            generateButton.setForeground(null);
            generateButton.putClientProperty("JButton.buttonType", "accent");
        }
    }

    private void setStatus(String message) {
        statusLabel.setText(message);
    }

    private void showError(String title, Throwable throwable) {
        String message = throwable == null || throwable.getMessage() == null
                ? "未知错误" : throwable.getMessage();
        String errorType = conciseErrorType(throwable);
        setStatus(title + "：" + errorType);
        String auditMessage = message.replace('\r', ' ').replace('\n', ' ');
        if (auditMessage.length() > 240) {
            auditMessage = auditMessage.substring(0, 240) + "...";
        }
        auditLogger.log("error", "title=" + title + " type="
                + (throwable == null ? "unknown" : throwable.getClass().getName())
                + " message=" + auditMessage);
        errorLogger.log(title, throwable);
        String modelHint = com.company.aicoding.ai.ModelConfigurationCheck.failureHint(throwable);
        boolean modelTask = title.contains("聊天") || title.contains("AI") || title.contains("生成修改") || title.contains("数据库查询");
        if (modelHint != null && modelTask) {
            setStatus(modelHint);
            if (JOptionPane.showOptionDialog(applicationHost, modelHint + "\n\n可打开模型设置核对服务地址、模型名称和 API Key；本地内网服务可能不需要 Key。", "无法完成模型对话",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null,
                    new Object[]{"打开模型设置", "关闭"}, "打开模型设置") == 0) openSettings();
            return;
        }
        JOptionPane.showMessageDialog(applicationHost, "错误类型：" + errorType
                + "\n" + oneLine(message, 700)
                + "\n\n详细原因已写入错误日志，请通过“错误日志”按钮查看。",
                title, JOptionPane.ERROR_MESSAGE);
    }

    private String conciseErrorType(Throwable throwable) {
        Throwable value = throwable;
        while (value != null) {
            if (value instanceof java.sql.SQLTimeoutException || value instanceof java.net.SocketTimeoutException) {
                return "操作超时";
            }
            if (value instanceof java.net.UnknownHostException || value instanceof java.net.ConnectException) {
                return "无法连接到服务或数据库";
            }
            if (value instanceof SQLException) {
                return "数据库执行或权限错误";
            }
            if (value instanceof IllegalArgumentException) {
                return "请求参数或 SQL 校验错误";
            }
            value = value.getCause();
        }
        return throwable instanceof IOException ? "文件读取或响应处理失败（详见日志）" : "应用处理错误";
    }

    private void openErrorLogFolder() {
        File directory = errorLogger.getLogDirectory();
        if (!directory.isDirectory()) {
            directory.mkdirs();
        }
        try {
            Desktop.getDesktop().open(directory);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(applicationHost, "错误日志目录：\n" + directory.getAbsolutePath(),
                    "错误日志", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private String selectedNodePaths(List<FileNode> nodes) {
        List<String> paths = new ArrayList<String>();
        for (FileNode node : nodes) {
            paths.add(node.getRelativePath());
        }
        return paths.toString();
    }

    private List<String> selectedNodePathList(List<FileNode> nodes) {
        List<String> paths = new ArrayList<String>();
        for (FileNode node : nodes) {
            paths.add(node.getRelativePath());
        }
        return paths;
    }

    private List<String> selectedFilePathList(List<SelectedFile> files) {
        List<String> paths = new ArrayList<String>();
        for (SelectedFile file : files) {
            paths.add(file.getRelativePath());
        }
        return paths;
    }

    private String changePaths(List<AiFileChange> changes) {
        return changePathList(changes).toString();
    }

    private List<String> changePathList(List<AiFileChange> changes) {
        List<String> paths = new ArrayList<String>();
        for (AiFileChange change : changes) {
            paths.add(change.getPath());
        }
        return paths;
    }

    private ConversationMessage appendConversationMessage(String role, String content, List<String> selectedPaths,
                                                         List<String> changedPaths, boolean applied) {
        return appendConversationMessage(role, content, selectedPaths, changedPaths, applied, new ArrayList<String>(),
                new ArrayList<AgentTraceStep>());
    }

    private ConversationMessage appendConversationMessage(String role, String content, List<String> selectedPaths,
                                                         List<String> changedPaths, boolean applied,
                                                         List<String> agentSteps) {
        return appendConversationMessage(role, content, selectedPaths, changedPaths, applied, agentSteps,
                new ArrayList<AgentTraceStep>());
    }

    private ConversationMessage appendConversationMessage(String role, String content, List<String> selectedPaths,
                                                         List<String> changedPaths, boolean applied,
                                                         List<String> agentSteps,
                                                         List<AgentTraceStep> agentTrace) {
        if (currentProject == null) {
            return null;
        }
        if("user".equals(role)) LocalMemory.considerUserMessage(content);
        ConversationMessage message = new ConversationMessage(role, content, System.currentTimeMillis());
        message.setSelectedPaths(selectedPaths);
        message.setChangedPaths(changedPaths);
        message.setAgentSteps(agentSteps);
        message.setAgentTrace(agentTrace);
        message.setApplied(applied);
        boolean firstUserMessage = conversationMessages.isEmpty() && "user".equals(role);
        conversationMessages.add(message);
        updateConversationTitleFromFirstUserMessage(message);
        saveConversationState();
        if (firstUserMessage && currentConversation != null) {
            refreshConversationList(projectStore.loadStartedConversations(currentProject.getId()), currentConversation.getId());
            refreshAssistantSidebar();
        }
        updateConversationArea();
        return message;
    }

    private void updateConversationTitleFromFirstUserMessage(ConversationMessage message) {
        if (currentProject == null || currentConversation == null || message == null
                || !"user".equals(message.getRole()) || message.getContent() == null
                || !ConversationTitles.isPlaceholder(currentConversation.getTitle())) {
            return;
        }
        String title = ConversationTitles.fromMessage(message.getContent());
        try {
            projectStore.renameConversation(currentProject.getId(), currentConversation.getId(), title);
            currentConversation.setTitle(title);
            currentConversation.setUpdatedAt(System.currentTimeMillis());
            refreshAssistantSidebar();
            refreshConversationList(availableConversations,
                    currentConversation == null ? null : currentConversation.getId());
        } catch (Exception ex) {
            auditLogger.log("conversation_rename_failed", "type=" + ex.getClass().getName());
        }
    }

    private void saveConversationState() {
        if (currentProject == null || currentConversation == null) {
            return;
        }
        conversationSummary = buildRollingConversationSummary();
        try {
            projectStore.saveConversation(currentProject.getId(), currentConversation.getId(),
                    historyMessagesForPersistence());
            projectStore.saveConversationSummary(currentProject.getId(), currentConversation.getId(), conversationSummary);
        } catch (Exception ex) {
            auditLogger.log("conversation_save_failed", "type=" + ex.getClass().getName());
        }
    }

    private void markLastAssistantApplied() {
        if (currentProject == null || currentConversation == null) {
            return;
        }
        for (int i = conversationMessages.size() - 1; i >= 0; i--) {
            ConversationMessage message = conversationMessages.get(i);
            if ("assistant".equals(message.getRole())) {
                message.setApplied(true);
                break;
            }
        }
        try {
            conversationSummary = buildRollingConversationSummary();
            projectStore.saveConversation(currentProject.getId(), currentConversation.getId(),
                    historyMessagesForPersistence());
            projectStore.saveConversationSummary(currentProject.getId(), currentConversation.getId(), conversationSummary);
        } catch (Exception ex) {
            auditLogger.log("conversation_save_failed", "type=" + ex.getClass().getName());
        }
        updateConversationArea();
    }

    private void appendUserMessageActions(StyledDocument document, ConversationMessage message,
                                          JTextArea composer) throws BadLocationException {
        String content = message.getContent();
        if (content == null || content.trim().isEmpty()) return;
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIScale.scale(5), 0));
        actions.setOpaque(false);
        JButton copy = new JButton("复制");
        JButton edit = new JButton("编辑");
        for (JButton action : Arrays.asList(copy, edit)) {
            styleLinkButton(action);
            action.setFont(action.getFont().deriveFont(uiFontSize(12)));
            actions.add(action);
        }
        copy.addActionListener(event -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(content), null);
            setStatus("已复制消息");
        });
        edit.addActionListener(event -> {
            if (!composer.isEditable() || !composer.isEnabled()) {
                setStatus("请等当前任务结束后再编辑消息。");
                return;
            }
            String draft = composer.getText();
            if (!draft.trim().isEmpty() && !draft.equals(content)
                    && JOptionPane.showConfirmDialog(applicationHost, "用这条历史消息替换当前草稿？",
                    "编辑消息", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            composer.setText(content);
            composer.setCaretPosition(composer.getDocument().getLength());
            composer.requestFocusInWindow();
        });

        int start = document.getLength();
        SimpleAttributeSet component = new SimpleAttributeSet();
        StyleConstants.setComponent(component, actions);
        document.insertString(start, " ", component);
        document.insertString(document.getLength(), "\n", null);
        SimpleAttributeSet paragraph = new SimpleAttributeSet();
        paragraph.addAttribute("userBubble", false);
        StyleConstants.setAlignment(paragraph, StyleConstants.ALIGN_RIGHT);
        StyleConstants.setRightIndent(paragraph, UIScale.scale(12f));
        document.setParagraphAttributes(start, 2, paragraph, true);
    }

    private void styleUserBubble(StyledDocument document, int start, int bodyEnd) throws BadLocationException {
        SimpleAttributeSet outside=new SimpleAttributeSet();outside.addAttribute("userBubble",Boolean.FALSE);document.setParagraphAttributes(start,document.getLength()-start,outside,false);
        while(bodyEnd>start && "\n".equals(document.getText(bodyEnd-1,1)))bodyEnd--;
        SimpleAttributeSet clearBackground=new SimpleAttributeSet();StyleConstants.setBackground(clearBackground,Color.WHITE);document.setCharacterAttributes(bodyEnd,document.getLength()-bodyEnd,clearBackground,false);
        int headerEnd = Math.min(document.getLength(), document.getParagraphElement(start).getEndOffset());
        SimpleAttributeSet header = new SimpleAttributeSet();
        StyleConstants.setLeftIndent(header, 0.0f);
        StyleConstants.setAlignment(header, 2);
        header.addAttribute("userBubble", Boolean.FALSE);
        document.setParagraphAttributes(start, headerEnd - start, header, false);
        if (headerEnd < bodyEnd) {
            SimpleAttributeSet body = new SimpleAttributeSet();
            body.addAttribute("userBubble", Boolean.TRUE);body.addAttribute("userBubbleGroup",Integer.valueOf(start));
            document.setParagraphAttributes(headerEnd, bodyEnd - headerEnd, body, false);
            SimpleAttributeSet color = new SimpleAttributeSet();
            StyleConstants.setBackground(color, new Color(232, 238, 248));
            document.setCharacterAttributes(headerEnd, bodyEnd - headerEnd, color, false);
        }
    }

    private float userMessagePreferredWidth(JTextPane pane, StyledDocument doc, int start, int end) throws BadLocationException {
        // The sender label occupies its own paragraph, outside the bubble.
        start = Math.min(end, doc.getParagraphElement(start).getEndOffset());
        int cp;
        float widest = 0.0f;
        float line = 0.0f;
        String text = doc.getText(start, Math.max(0,end-start));
        for (int i = 0; i < text.length(); i += Character.charCount(cp)) {
            cp = text.codePointAt(i);
            if (cp == 10) {
                widest = Math.max(widest, line);
                line = 0.0f;
                continue;
            }
            AttributeSet attrs = doc.getCharacterElement(start + i).getAttributes();
            Font font = new Font(StyleConstants.getFontFamily(attrs), StyleConstants.isBold(attrs) ? 1 : 0, StyleConstants.getFontSize(attrs));
            line += (float)pane.getFontMetrics(font).stringWidth(new String(Character.toChars(cp)));
        }
        widest = Math.max(widest, line);
        return widest * (float)((ConversationTextPane)pane).zoom + 8f;
    }

    private void updateConversationArea() {
        refreshContextIndicator(false);
        if (conversationArea == null) {
            return;
        }
        refreshComposerLayouts(conversationArea);
        ((ConversationTextPane)conversationArea).beginRendering();
        StyledDocument document = conversationArea.getStyledDocument();
        try {
            document.remove(0, document.getLength());SimpleAttributeSet initialParagraph=new SimpleAttributeSet();StyleConstants.setAlignment(initialParagraph,StyleConstants.ALIGN_LEFT);StyleConstants.setLeftIndent(initialParagraph,0);StyleConstants.setRightIndent(initialParagraph,0);initialParagraph.addAttribute("userBubble",Boolean.FALSE);document.setParagraphAttributes(0,0,initialParagraph,true);
            if (conversationMessages.isEmpty()) {
                insertEmptyConversationGuide(document);
            } else {
                for (int i = 0; i < conversationMessages.size(); i++) {
                    ConversationMessage message = conversationMessages.get(i);
                    boolean userMessage = "user".equals(message.getRole());
                    boolean latest = i == conversationMessages.size() - 1;
                    int messageStart = document.getLength();
                    Color tint = Color.WHITE;
                    Color accent = userMessage ? new Color(75, 85, 99) : new Color(66, 95, 138);
                    SimpleAttributeSet header = conversationTextStyle(accent, tint, 13, true);
                    if (!userMessage) appendAssistantAvatar(document,latest);
                    else document.insertString(document.getLength(), "● 用户"+(latest?"  （最新）":"")+"\n", header);
                    if (!userMessage) appendThinking(document, message, tint, buildExecutionProcessKey(false, message, i));

                    SimpleAttributeSet normal = conversationTextStyle(new Color(35, 42, 48), tint, 13, false);
                    SimpleAttributeSet bold = conversationTextStyle(new Color(35, 42, 48), tint, 13, true);
                    SimpleAttributeSet heading = conversationTextStyle(accent, tint, 15, true);
                    SimpleAttributeSet code = conversationTextStyle(new Color(45, 52, 58),
                            new Color(232, 237, 242), 13, false);
                    appendConversationMarkdown(conversationArea, document, message.getContent(), normal, bold, heading, code);
                    int userBodyEnd=document.getLength();

                    for(KnowledgeLibrary.Citation citation:message.getKnowledgeCitations()){
                        JButton source=new JButton("["+citation.number+"] "+citation.name+" · "+citation.location);styleLinkButton(source);source.setToolTipText("查看引用原文与具体位置");source.addActionListener(e->LocalKnowledge.showCitation(applicationHost,citation));
                        SimpleAttributeSet link=new SimpleAttributeSet();StyleConstants.setComponent(link,source);document.insertString(document.getLength(),"\n",null);document.insertString(document.getLength()," ",link);
                    }
                    SimpleAttributeSet metadata = conversationTextStyle(new Color(92, 105, 116), tint, 12, false);
                    if (!userMessage && message.getTaskStatus() != null
                            && !"idle".equals(message.getTaskStatus())) {
                        document.insertString(document.getLength(), "\n" + taskLabel(message.getTaskStatus())
                                + (message.getTaskAction().trim().length() == 0 ? "" : " · " + message.getTaskAction()), metadata);
                    }
                    if (!message.getSelectedPaths().isEmpty()) {
                        appendCollapsiblePaths(document, message.getSelectedPaths(), "参考文件", tint,
                                buildExecutionProcessKey(false, message, i) + ":references");
                    }
                    if (!message.getChangedPaths().isEmpty()) {
                        appendCollapsiblePaths(document, message.getChangedPaths(),
                                "修改文件" + (message.isApplied() ? "（已应用）" : "（未应用）"), tint,
                                buildExecutionProcessKey(false, message, i) + ":changes");
                    }
                    appendMessageProcess(document, message, tint, userMessage,
                            buildExecutionProcessKey(false, message, i));
                    document.insertString(document.getLength(), "\n", normal);
                    SimpleAttributeSet alignment = new SimpleAttributeSet();
                    StyleConstants.setSpaceAbove(alignment, 0);
                    StyleConstants.setSpaceBelow(alignment, UIScale.scale(3f));
                    StyleConstants.setLineSpacing(alignment, 0.08f);
                    StyleConstants.setAlignment(alignment, StyleConstants.ALIGN_LEFT);
                    StyleConstants.setLeftIndent(alignment,0);
                    alignment.addAttribute(ConversationTextPane.USER_MESSAGE_WIDTH,userMessage?userMessagePreferredWidth(conversationArea,document,messageStart,userBodyEnd):-1f);
                    StyleConstants.setRightIndent(alignment,UIScale.scale(12f));
                    document.setParagraphAttributes(messageStart, document.getLength() - messageStart, alignment, false);
                    if (userMessage) {
                        styleUserBubble(document, messageStart, userBodyEnd);
                        appendUserMessageActions(document, message, requirementArea);
                    }
                }
            }
        } catch (BadLocationException ex) {
            conversationArea.setText("对话显示失败：" + ex.getMessage());
        }
        ((ConversationTextPane) conversationArea).finishRendering();
    }

    private void appendThinking(StyledDocument document, ConversationMessage message, Color tint, String baseKey)
            throws BadLocationException {
        if (!message.isThinkingRequested() && message.getThinkingContent().isEmpty()) return;
        String key = baseKey + ":thinking";
        boolean open = message.isThinkingRunning() || expandedExecutionProcesses.contains(key);
        JButton toggle = new JButton((message.isThinkingRunning() ? "思考中" : "思考过程")
                + "（" + message.getThinkingContent().length() + " 字符）", WorkspaceTheme.sectionChevron(!open));
        toggle.setFont(WorkspaceTheme.bodyFont());
        toggle.setForeground(MUTED_TEXT_COLOR); toggle.setContentAreaFilled(false); toggle.setBorderPainted(false);
        toggle.setMargin(new Insets(0,0,0,0)); toggle.setEnabled(!message.isThinkingRunning());
        toggle.addActionListener(e -> {
            ((ConversationTextPane)(key.startsWith("database:")?databaseConversationArea:conversationArea)).pauseFollowing();
            if (!expandedExecutionProcesses.remove(key)) expandedExecutionProcesses.add(key);
            if (key.startsWith("database:")) updateDatabaseConversationArea(); else updateConversationArea();
        });
        SimpleAttributeSet style = new SimpleAttributeSet(); StyleConstants.setComponent(style, toggle);
        document.insertString(document.getLength(), " ", style);
        document.insertString(document.getLength(), "\n", null);
        String visible = message.getThinkingContent();
        if (message.isThinkingRunning() && visible.length() > 8000)
            visible = "[实时显示最近 8000 字符，结束后展开可查看完整思考]\n" + visible.substring(visible.length()-8000);
        if (open) document.insertString(document.getLength(), visible.isEmpty()
                ? "等待接口返回独立思考内容…\n" : visible + "\n",
                conversationTextStyle(MUTED_TEXT_COLOR, tint, 12, false));
        else if (message.getThinkingContent().isEmpty()) document.insertString(document.getLength(),
                "接口未返回可展示的独立思考内容，无法据此确认是否思考。\n", conversationTextStyle(MUTED_TEXT_COLOR,tint,12,false));
    }

    private void appendOutputFileLinks(StyledDocument document,List<String> paths) throws BadLocationException {
        final File ownerRoot=projectRoot;if(ownerRoot==null)return;
        for(String path:paths){
            final File target;try{target=com.company.aicoding.office.OfficeTools.resolve(ownerRoot,path);}catch(Exception invalid){continue;}
            RecentDocuments.remember(target);
            JButton link=new JButton("文件："+target.getName());link.setToolTipText(target.getAbsolutePath());link.setFont(WorkspaceTheme.bodyFont());link.setForeground(new Color(37,99,185));link.setBackground(new Color(232, 238, 248));link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            link.addActionListener(e->{try{if(!target.isFile())throw new IOException("文件不存在或已移动："+target);Desktop.getDesktop().open(target);}catch(Exception ex){showError("打开文件失败",ex);}});
            JPopupMenu menu=new JPopupMenu();JMenuItem folder=new JMenuItem("打开所在位置");folder.addActionListener(e->{try{if(System.getProperty("os.name").toLowerCase().contains("win"))new ProcessBuilder("explorer.exe","/select,",target.getAbsolutePath()).start();else Desktop.getDesktop().open(target.getParentFile());}catch(Exception ex){showError("打开所在位置失败",ex);}});menu.add(folder);
            JMenu with=new JMenu("打开方式");JMenuItem preview=new JMenuItem("东曜·灵犀内置预览");preview.addActionListener(e->openOfficePreview(target,true));preview.setEnabled(OfficePreviewPanel.supports(target));with.add(preview);for(final ExternalEditor editor:discoverExternalEditors()){JMenuItem item=new JMenuItem(editor.name);item.addActionListener(e->openWithExecutable(target,editor.executable,editor.name));with.add(item);}JMenuItem system=new JMenuItem("更多软件…");system.addActionListener(e->showSystemOpenWithPicker(target));with.add(system);menu.add(with);link.setComponentPopupMenu(menu);
            SimpleAttributeSet component=new SimpleAttributeSet();StyleConstants.setComponent(component,link);document.insertString(document.getLength(),"\n",null);document.insertString(document.getLength()," ",component);document.insertString(document.getLength(),"\n",null);
        }
    }

    private void appendCollapsiblePaths(StyledDocument document, List<String> paths, String label,
                                        Color tint, final String key) throws BadLocationException {
        if(key.endsWith(":changes")){
            List<String> documents=new ArrayList<>(),changes=new ArrayList<>();
            for(String path:paths){
                boolean office=path.toLowerCase(java.util.Locale.ROOT).matches(".*\\.(docx?|xlsx?|pptx?|pdf)$");
                boolean pending=false;if(currentResponse!=null&&!label.contains("已应用"))pending=changePathList(currentResponse.getChanges()).contains(path);
                boolean exists=false;try{exists=projectRoot!=null&&com.company.aicoding.office.OfficeTools.resolve(projectRoot,path).isFile();}catch(Exception ignored){}
                if(office&&exists&&!pending)documents.add(path);else changes.add(path);
            }
            if(!documents.isEmpty())appendOutputFileLinks(document,documents);
            if(changes.isEmpty())return;
            paths=changes;
            if(label.contains("未应用"))document.insertString(document.getLength(),"\n代码修改尚未应用，请在上方点击“应用当前”或“应用全部”后查看文件。\n",conversationTextStyle(MUTED_TEXT_COLOR,tint,12,false));
        }
        boolean expanded = expandedExecutionProcesses.contains(key);
        JButton button = new JButton(label + "（" + paths.size() + " 个）", WorkspaceTheme.sectionChevron(!expanded));
        button.setFont(WorkspaceTheme.bodyFont());
        button.setForeground(MUTED_TEXT_COLOR);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(e -> {
            JTextPane area = key.startsWith("database:") ? databaseConversationArea : conversationArea;
            ((ConversationTextPane)area).pauseFollowing();
            final javax.swing.JViewport viewport = (javax.swing.JViewport) SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, area);
            final java.awt.Point position = viewport == null ? null : viewport.getViewPosition();
            if (!expandedExecutionProcesses.remove(key)) expandedExecutionProcesses.add(key);
            if (key.startsWith("database:")) updateDatabaseConversationArea(); else updateConversationArea();
            if (viewport != null) SwingUtilities.invokeLater(() -> viewport.setViewPosition(position));
        });
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setComponent(style, button);
        document.insertString(document.getLength(), "\n", null);
        document.insertString(document.getLength(), " ", style);
        if (expanded) {
            SimpleAttributeSet detail = conversationTextStyle(MUTED_TEXT_COLOR, tint, 12, false);
            for (String path : paths) document.insertString(document.getLength(), "\n" + path, detail);
        }
    }

    private void appendMessageProcess(StyledDocument document, ConversationMessage message, Color tint,
                                      boolean userMessage, final String processKey) throws BadLocationException {
        if (userMessage || message == null) {
            return;
        }
        List<AgentTraceStep> trace = message.getAgentTrace();
        List<String> steps = message.getAgentSteps();
        if ((trace == null || trace.isEmpty()) && (steps == null || steps.isEmpty())) {
            return;
        }
        boolean expanded = expandedExecutionProcesses.contains(processKey);
        JButton toggle = new JButton("执行过程", WorkspaceTheme.sectionChevron(!expanded));
        toggle.setFont(WorkspaceTheme.bodyFont().deriveFont(Font.BOLD));
        toggle.setForeground(MUTED_TEXT_COLOR);
        toggle.setBorderPainted(false);
        toggle.setContentAreaFilled(false);
        toggle.setFocusPainted(false);
        toggle.setOpaque(false);
        toggle.setMargin(new Insets(0, 0, 0, 0));
        toggle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        toggle.setToolTipText(expanded ? "点击收起执行过程" : "点击展开执行过程");
        toggle.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (expandedExecutionProcesses.contains(processKey)) {
                    expandedExecutionProcesses.remove(processKey);
                } else {
                    expandedExecutionProcesses.add(processKey);
                }
                ((ConversationTextPane)(processKey.startsWith("database:")?databaseConversationArea:conversationArea)).pauseFollowing();
                if (processKey.startsWith("database:")) {
                    updateDatabaseConversationArea();
                } else {
                    updateConversationArea();
                }
            }
        });
        SimpleAttributeSet title = new SimpleAttributeSet();
        StyleConstants.setComponent(title, toggle);
        SimpleAttributeSet detail = conversationTextStyle(MUTED_TEXT_COLOR, tint, 12, false);
        document.insertString(document.getLength(), "\n\n", detail);
        document.insertString(document.getLength(), " ", title);
        if (!expanded) {
            return;
        }
        if (trace != null && !trace.isEmpty()) {
            for (AgentTraceStep step : trace) {
                document.insertString(document.getLength(), "\n• " + oneLine(step.toDisplayText(), 520), detail);
            }
        } else {
            for (String step : steps) {
                document.insertString(document.getLength(), "\n• " + oneLine(step, 520), detail);
            }
        }
    }

    private String buildExecutionProcessKey(boolean database, ConversationMessage message, int index) {
        long timestamp = message == null ? 0L : message.getTimestamp();
        return (database ? "database:" : "project:") + timestamp + ":" + index;
    }

    private SimpleAttributeSet conversationTextStyle(Color foreground, Color background, int size, boolean bold) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        Font uiFont = UIManager.getFont("defaultFont");
        if (uiFont == null) uiFont = UIManager.getFont("Label.font");
        StyleConstants.setFontFamily(style, uiFont == null ? Font.SANS_SERIF : uiFont.getFamily());
        StyleConstants.setFontSize(style, scaledRichTextSize(size));
        StyleConstants.setForeground(style, foreground);
        StyleConstants.setBackground(style, background);
        StyleConstants.setBold(style, bold);
        return style;
    }

    static int scaledRichTextSize(int size) {
        // StyledDocument does not inherit FlatLaf's normal component scaling.
        // Apply the same user scale so chat and trace text stay readable on Win10 HiDPI displays.
        return Math.max(size, Math.round(size * UIScale.getUserScaleFactor()));
    }

    private void appendConversationMarkdown(JTextPane owner, StyledDocument document, String markdown,
                                            SimpleAttributeSet normal, SimpleAttributeSet bold,
                                            SimpleAttributeSet heading, SimpleAttributeSet code)
            throws BadLocationException {
        String value = markdown == null ? "" : markdown;
        String[] lines = value.split("\\r?\\n", -1);
        boolean inCodeBlock = false;
        SimpleAttributeSet spacer = new SimpleAttributeSet(normal);
        StyleConstants.setFontSize(spacer, Math.max(3, StyleConstants.getFontSize(normal) / 3));
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            MessageCodeBlock.Fence fence=MessageCodeBlock.parse(lines,i);
            if(fence!=null){
                document.insertString(document.getLength(),"\n",normal);
                SimpleAttributeSet block=new SimpleAttributeSet();
                StyleConstants.setComponent(block,new MessageCodeBlock(owner,fence.language,fence.source));
                document.insertString(document.getLength()," ",block);
                document.insertString(document.getLength(),"\n",normal);
                i=fence.end;continue;
            }
            boolean blank = !inCodeBlock && trimmed.isEmpty();
            if (blank && i > 0 && lines[i-1].trim().isEmpty()) continue;
            if (trimmed.startsWith("```") && trimmed.endsWith("```") && trimmed.length() > 6) {
                appendMarkdownInline(document, trimmed.substring(3, trimmed.length() - 3).trim(),
                        normal, bold, code);
            } else if (trimmed.startsWith("```")) {
                inCodeBlock = !inCodeBlock;
            } else if (inCodeBlock) {
                document.insertString(document.getLength(), line, code);
            } else if (trimmed.startsWith("#")) {
                int start = 0;
                while (start < line.length() && line.charAt(start) == '#') {
                    start++;
                }
                while (start < line.length() && line.charAt(start) == ' ') {
                    start++;
                }
                appendMarkdownInline(document, line.substring(start), heading, heading, code);
            } else {
                appendMarkdownInline(document, line, normal, bold, code);
            }
            if (i < lines.length - 1) {
                document.insertString(document.getLength(), "\n", blank ? spacer : normal);
            }
        }
    }

    private void renderMarkdown(JTextPane pane, String markdown) {
        StyledDocument document = pane.getStyledDocument();
        try {
            document.remove(0, document.getLength());SimpleAttributeSet initialParagraph=new SimpleAttributeSet();StyleConstants.setAlignment(initialParagraph,StyleConstants.ALIGN_LEFT);StyleConstants.setLeftIndent(initialParagraph,0);StyleConstants.setRightIndent(initialParagraph,0);initialParagraph.addAttribute("userBubble",Boolean.FALSE);document.setParagraphAttributes(0,0,initialParagraph,true);
            SimpleAttributeSet normal = new SimpleAttributeSet();
            StyleConstants.setFontFamily(normal, WorkspaceTheme.bodyFont().getFamily());
            StyleConstants.setFontSize(normal, WorkspaceTheme.bodyFont().getSize());
            SimpleAttributeSet bold = new SimpleAttributeSet(normal);
            StyleConstants.setBold(bold, true);
            SimpleAttributeSet heading = new SimpleAttributeSet(bold);
            StyleConstants.setFontSize(heading, scaledRichTextSize(15));
            SimpleAttributeSet code = new SimpleAttributeSet(normal);
            StyleConstants.setFontFamily(code, Font.MONOSPACED);
            StyleConstants.setBackground(code, new Color(242, 244, 247));

            String value = markdown == null ? "" : markdown;
            String[] lines = value.split("\\r?\\n", -1);
            boolean inCodeBlock = false;
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i];
                String trimmed = line.trim();
                if (trimmed.startsWith("```") && trimmed.endsWith("```") && trimmed.length() > 6) {
                    String inlineCode = trimmed.substring(3, trimmed.length() - 3).trim();
                    document.insertString(document.getLength(), inlineCode, code);
                } else if (trimmed.startsWith("```")) {
                    inCodeBlock = !inCodeBlock;
                } else if (inCodeBlock) {
                    document.insertString(document.getLength(), line, code);
                } else if (trimmed.startsWith("#")) {
                    int start = 0;
                    while (start < line.length() && line.charAt(start) == '#') {
                        start++;
                    }
                    while (start < line.length() && line.charAt(start) == ' ') {
                        start++;
                    }
                    appendMarkdownInline(document, line.substring(start), heading, bold, code);
                } else {
                    appendMarkdownInline(document, line, normal, bold, code);
                }
                if (i < lines.length - 1) {
                    document.insertString(document.getLength(), "\n", normal);
                }
            }
        } catch (BadLocationException ex) {
            pane.setText(markdown == null ? "" : markdown);
        }
    }

    static void appendMarkdownInline(StyledDocument document, String line, SimpleAttributeSet normal,
                                      SimpleAttributeSet bold, SimpleAttributeSet code) throws BadLocationException {
        Pattern pattern = Pattern.compile("(\\*\\*|__)(.+?)\\1|`([^`]+)`");
        Matcher matcher = pattern.matcher(line == null ? "" : line);
        int cursor = 0;
        while (matcher.find()) {
            if (matcher.start() > cursor) {
                document.insertString(document.getLength(), line.substring(cursor, matcher.start()), normal);
            }
            if (matcher.group(2) != null) {
                document.insertString(document.getLength(), matcher.group(2), bold);
            } else {
                document.insertString(document.getLength(), matcher.group(3), code);
            }
            cursor = matcher.end();
        }
        if (cursor < (line == null ? 0 : line.length())) {
            document.insertString(document.getLength(), line.substring(cursor), normal);
        }
    }

    private ConversationMessage appendDatabaseConversationMessage(String role, String content,
                                                                    List<String> selectedPaths,
                                                                    List<String> changedPaths, boolean applied) {
        return appendDatabaseConversationMessage(role, content, selectedPaths, changedPaths, applied,
                new ArrayList<String>(), new ArrayList<AgentTraceStep>());
    }

    private ConversationMessage appendDatabaseConversationMessage(String role, String content,
                                                                    List<String> selectedPaths,
                                                                    List<String> changedPaths, boolean applied,
                                                                    List<String> agentSteps,
                                                                    List<AgentTraceStep> agentTrace) {
        if("user".equals(role)) LocalMemory.considerUserMessage(content);
        ConversationMessage message = new ConversationMessage(role, content, System.currentTimeMillis());
        message.setSelectedPaths(selectedPaths);
        message.setChangedPaths(changedPaths);
        message.setAgentSteps(agentSteps);
        message.setAgentTrace(agentTrace);
        message.setApplied(applied);
        databaseConversationMessages.add(message);
        if("user".equals(role)&&currentDatabaseConversation!=null&&ConversationTitles.isPlaceholder(currentDatabaseConversation.getTitle()))try{String title=ConversationTitles.fromMessage(content);projectStore.renameConversation(DATABASE_CONVERSATION_SCOPE,currentDatabaseConversation.getId(),title);currentDatabaseConversation.setTitle(title);}catch(IOException ex){auditLogger.log("conversation_rename_failed",ex.getClass().getName());}
        saveDatabaseConversationState();
        updateDatabaseConversationArea();
        return message;
    }

    private void saveDatabaseConversationState() {
        databaseConversationSummary = buildDatabaseRollingSummary();
        if (currentDatabaseConversation == null) {
            return;
        }
        try {
            projectStore.saveConversation(DATABASE_CONVERSATION_SCOPE, currentDatabaseConversation.getId(),
                    databaseConversationMessages);
            projectStore.saveConversationSummary(DATABASE_CONVERSATION_SCOPE, currentDatabaseConversation.getId(),
                    databaseConversationSummary);
            projectStore.saveDatabaseSessionState(DATABASE_CONVERSATION_SCOPE, currentDatabaseConversation.getId(),
                    databaseSessionState);
            availableDatabaseConversations = projectStore.loadConversations(DATABASE_CONVERSATION_SCOPE);
        } catch (Exception ex) {
            errorLogger.log("保存数据库对话失败", ex);
        }
    }

    private void initializeDatabaseConversations() {
        try {
            availableDatabaseConversations = projectStore.loadConversations(DATABASE_CONVERSATION_SCOPE);
            if (availableDatabaseConversations.isEmpty()) {
                availableDatabaseConversations.add(projectStore.createConversation(
                        DATABASE_CONVERSATION_SCOPE, "数据库新对话"));
            }
            switchDatabaseConversation(availableDatabaseConversations.get(0));
        } catch (Exception ex) {
            errorLogger.log("初始化数据库对话失败", ex);
            databaseConversationMessages = new ArrayList<ConversationMessage>();
        }
    }

    private void switchDatabaseConversation(ConversationRecord conversation) {
        if (conversation == null) {
            return;
        }
        if (currentDatabaseConversation != null
                && !currentDatabaseConversation.getId().equals(conversation.getId())) {
            saveDatabaseConversationState();
        }
        currentDatabaseConversation = conversation;
        databaseAttachments.setScope(conversation.getId());
        databaseConversationMessages = projectStore.loadConversation(
                DATABASE_CONVERSATION_SCOPE, conversation.getId());
        databaseConversationSummary = projectStore.loadConversationSummary(
                DATABASE_CONVERSATION_SCOPE, conversation.getId());
        databaseSessionState = projectStore.loadDatabaseSessionState(DATABASE_CONVERSATION_SCOPE, conversation.getId());
        if (databaseSessionState.isEmpty()) {
            databaseSessionState = recoverDatabaseSessionState();
        }
        if (databaseConversationListButton != null) {
            databaseConversationListButton.setToolTipText("当前对话：" + conversation.getTitle());
        }
        updateDatabaseConversationArea();
    }

    private void showDatabaseConversationMenu() {
        final JPopupMenu menu = new JPopupMenu();
        availableDatabaseConversations = projectStore.loadConversations(DATABASE_CONVERSATION_SCOPE);
        for (final ConversationRecord conversation : availableDatabaseConversations) {
            boolean current = currentDatabaseConversation != null
                    && conversation.getId().equals(currentDatabaseConversation.getId());
            JMenuItem item = new JMenuItem(conversation.getTitle() + (current ? "（当前）" : ""));
            item.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    switchDatabaseConversation(conversation);
                }
            });
            menu.add(item);
        }
        menu.addSeparator();
        JMenuItem create = new JMenuItem("新建数据库对话");
        create.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                createDatabaseConversation();
            }
        });
        menu.add(create);
        JMenuItem delete = new JMenuItem("删除当前对话");
        delete.setEnabled(currentDatabaseConversation != null);
        delete.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteCurrentDatabaseConversation();
            }
        });
        menu.add(delete);
        JMenuItem recycle = new JMenuItem("回收站");
        recycle.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openDatabaseConversationRecycleBin();
            }
        });
        menu.add(recycle);
        menu.show(databaseConversationListButton, 0, databaseConversationListButton.getHeight());
    }

    private void createDatabaseConversation() {
        String title = JOptionPane.showInputDialog(applicationHost, "请输入对话名称：", "数据库新对话");
        if (title == null) {
            return;
        }
        try {
            ConversationRecord created = projectStore.createConversation(DATABASE_CONVERSATION_SCOPE, title);
            availableDatabaseConversations = projectStore.loadConversations(DATABASE_CONVERSATION_SCOPE);
            switchDatabaseConversation(created);
            setStatus("已新建数据库对话：" + created.getTitle());
        } catch (Exception ex) {
            showError("新建数据库对话失败", ex);
        }
    }

    private void deleteCurrentDatabaseConversation() {
        if (currentDatabaseConversation == null) {
            return;
        }
        int option = JOptionPane.showConfirmDialog(applicationHost,
                "确认删除对话“" + currentDatabaseConversation.getTitle() + "”？\n删除后可在回收站恢复。",
                "删除数据库对话", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (option != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            saveDatabaseConversationState();
            projectStore.archiveConversation(DATABASE_CONVERSATION_SCOPE, currentDatabaseConversation.getId());
            availableDatabaseConversations = projectStore.loadConversations(DATABASE_CONVERSATION_SCOPE);
            if (availableDatabaseConversations.isEmpty()) {
                availableDatabaseConversations.add(projectStore.createConversation(
                        DATABASE_CONVERSATION_SCOPE, "数据库新对话"));
            }
            currentDatabaseConversation = null;
            switchDatabaseConversation(availableDatabaseConversations.get(0));
        } catch (Exception ex) {
            showError("删除数据库对话失败", ex);
        }
    }

    private void openDatabaseConversationRecycleBin() {
        final List<ConversationRecord> archived = projectStore.loadArchivedConversations(DATABASE_CONVERSATION_SCOPE);
        if (archived.isEmpty()) {
            JOptionPane.showMessageDialog(applicationHost, "数据库对话回收站为空。");
            return;
        }
        ConversationRecord selected = (ConversationRecord) JOptionPane.showInputDialog(applicationHost,
                "选择要恢复的数据库对话：", "回收站", JOptionPane.PLAIN_MESSAGE,
                null, archived.toArray(), archived.get(0));
        if (selected == null) {
            return;
        }
        try {
            projectStore.restoreConversation(DATABASE_CONVERSATION_SCOPE, selected.getId());
            availableDatabaseConversations = projectStore.loadConversations(DATABASE_CONVERSATION_SCOPE);
            switchDatabaseConversation(selected);
        } catch (Exception ex) {
            showError("恢复数据库对话失败", ex);
        }
    }

    private void clearDatabaseConversation() {
        if (databaseConversationMessages.isEmpty()) {
            return;
        }
        int option = JOptionPane.showConfirmDialog(applicationHost,
                "确认清空数据库操作历史？\n不会影响数据库中的任何数据。",
                "清空数据库操作历史", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (option != JOptionPane.YES_OPTION) {
            return;
        }
        databaseConversationMessages = new ArrayList<ConversationMessage>();
        databaseConversationSummary = "";
        String key = contextConversationKey(true);
        if (key != null) {
            try {
                projectStore.saveContextCheckpoint(DATABASE_CONVERSATION_SCOPE, currentDatabaseConversation.getId(), 0);
            } catch (IOException ex) {
                auditLogger.log("context_checkpoint_clear_failed", ex.getClass().getName());
            }
            contextCheckpoints.put(key, 0L);
            compactedContexts.remove(key);
            contextUsage.remove(key);
        }
        databaseSessionState = new DatabaseSessionState();
        saveDatabaseConversationState();
        updateDatabaseConversationArea();
        setStatus("已清空数据库操作历史。");
    }

    private void updateDatabaseConversationArea() {
        refreshContextIndicator(true);
        if (databaseConversationArea == null) {
            return;
        }
        refreshComposerLayouts(databaseConversationArea);
        ((ConversationTextPane)databaseConversationArea).beginRendering();
        StyledDocument document = databaseConversationArea.getStyledDocument();
        try {
            document.remove(0, document.getLength());SimpleAttributeSet initialParagraph=new SimpleAttributeSet();StyleConstants.setAlignment(initialParagraph,StyleConstants.ALIGN_LEFT);StyleConstants.setLeftIndent(initialParagraph,0);StyleConstants.setRightIndent(initialParagraph,0);initialParagraph.addAttribute("userBubble",Boolean.FALSE);document.setParagraphAttributes(0,0,initialParagraph,true);
            if (databaseConversationMessages.isEmpty()) {
                SimpleAttributeSet emptyStyle = conversationTextStyle(
                        new Color(111, 120, 133), Color.WHITE, 13, false);
                document.insertString(0,
                        "这里是独立的数据库操作记录。\n\n"
                                + "每次操作都会读取最新数据库结构；数据和表结构变更在执行前必须确认。\n"
                                + "未查询到记录时不会根据模型推测结果。",
                        emptyStyle);
            } else {
                for (int i = 0; i < databaseConversationMessages.size(); i++) {
                    ConversationMessage message = databaseConversationMessages.get(i);
                    boolean user = "user".equals(message.getRole());
                    boolean latest = i == databaseConversationMessages.size() - 1;
                    int messageStart = document.getLength();
                    Color accent = user ? new Color(75, 85, 99) : new Color(66, 95, 138);
                    Color tint = Color.WHITE;
                    SimpleAttributeSet role = conversationTextStyle(accent, tint, 13, true);
                    SimpleAttributeSet normal = conversationTextStyle(new Color(35, 42, 48), tint, 13, false);
                    SimpleAttributeSet bold = conversationTextStyle(new Color(35, 42, 48), tint, 13, true);
                    SimpleAttributeSet heading = conversationTextStyle(accent, tint, 14, true);
                    SimpleAttributeSet code = conversationTextStyle(new Color(45, 52, 58),
                            new Color(232, 237, 242), 13, false);
                    if (!user) appendAssistantAvatar(document,latest);
                    else document.insertString(document.getLength(),"● 用户"+(latest?"  （最新）":"")+"\n",role);
                    if (!user) appendThinking(document, message, tint, buildExecutionProcessKey(true, message, i));
                    appendConversationMarkdown(databaseConversationArea, document,
                            message.getContent() == null ? "" : message.getContent(),
                            normal, bold, heading, code);
                    int userBodyEnd=document.getLength();
                    if (!message.getSelectedPaths().isEmpty()) {
                        appendCollapsiblePaths(document, message.getSelectedPaths(), "参考文件", tint,
                                buildExecutionProcessKey(true, message, i) + ":references");
                    }
                    if (!user) appendDatabaseMessageSql(document, message);
                    appendMessageProcess(document, message, tint, user,
                            buildExecutionProcessKey(true, message, i));
                    document.insertString(document.getLength(), "\n", normal);
                    SimpleAttributeSet alignment = new SimpleAttributeSet();
                    StyleConstants.setSpaceAbove(alignment, 0);
                    StyleConstants.setSpaceBelow(alignment, UIScale.scale(3f));
                    StyleConstants.setLineSpacing(alignment, 0.08f);
                    StyleConstants.setAlignment(alignment, StyleConstants.ALIGN_LEFT);
                    StyleConstants.setLeftIndent(alignment,0);
                    alignment.addAttribute(ConversationTextPane.USER_MESSAGE_WIDTH,user?userMessagePreferredWidth(databaseConversationArea,document,messageStart,userBodyEnd):-1f);
                    StyleConstants.setRightIndent(alignment,UIScale.scale(12f));
                    document.setParagraphAttributes(messageStart, document.getLength() - messageStart, alignment, false);
                    if (user) {
                        styleUserBubble(document, messageStart, userBodyEnd);
                        appendUserMessageActions(document, message, databaseRequirementArea);
                    }
                }
            }
        } catch (BadLocationException ex) {
            databaseConversationArea.setText("数据库操作记录显示失败：" + ex.getMessage());
        }
        ((ConversationTextPane) databaseConversationArea).finishRendering();
    }

    private void appendDatabaseMessageSql(StyledDocument document, ConversationMessage message) throws BadLocationException {
        if (message.getAgentTrace() == null) return;
        java.util.Set<String> shown = new java.util.LinkedHashSet<String>();
        boolean writeExecuted = false;
        for (AgentTraceStep entry : message.getAgentTrace()) {
            if ("databaseWriteExecuted".equals(entry.getAction())) writeExecuted = true;
        }
        for (AgentTraceStep step : message.getAgentTrace()) {
            if (!"databaseSql".equals(step.getAction())) continue;
            final String sql = step.getResultSummary();
            if (sql == null || sql.trim().isEmpty() || !shown.add(sql)) continue;
            document.insertString(document.getLength(), "\n", null);
            SimpleAttributeSet cardStyle = new SimpleAttributeSet();
            StyleConstants.setComponent(cardStyle, new SqlMessageCard(databaseConversationArea, sql,
                    "未执行".equals(step.getInputSummary()) && !writeExecuted));
            document.insertString(document.getLength(), " ", cardStyle);
            document.insertString(document.getLength(), "\n", null);
        }
    }

    private void updateDatabaseTraceArea() {
        if (databaseTraceArea == null) {
            return;
        }
        ConversationMessage tracedMessage = null;
        for (int i = databaseConversationMessages.size() - 1; i >= 0; i--) {
            ConversationMessage message = databaseConversationMessages.get(i);
            if (!message.getAgentTrace().isEmpty() || !message.getAgentSteps().isEmpty()) {
                tracedMessage = message;
                break;
            }
        }
        if (tracedMessage == null) {
            databaseTraceArea.setText("数据库操作步骤会显示在这里。\n\nSQL、执行结果和错误会分块显示；写入前会先校验并请求确认。\n\n错误日志：\n"
                    + errorLogger.getLogFile().getAbsolutePath());
            databaseTraceArea.setCaretPosition(0);
            return;
        }
        StyledDocument document = databaseTraceArea.getStyledDocument();
        try {
            document.remove(0, document.getLength());SimpleAttributeSet initialParagraph=new SimpleAttributeSet();StyleConstants.setAlignment(initialParagraph,StyleConstants.ALIGN_LEFT);StyleConstants.setLeftIndent(initialParagraph,0);StyleConstants.setRightIndent(initialParagraph,0);initialParagraph.addAttribute("userBubble",Boolean.FALSE);document.setParagraphAttributes(0,0,initialParagraph,true);
            if (!tracedMessage.getAgentTrace().isEmpty()) {
                for (AgentTraceStep step : tracedMessage.getAgentTrace()) {
                    appendDatabaseTraceBlock(document, step);
                }
            } else {
                SimpleAttributeSet normal = databaseTraceStyle(TEXT_COLOR, PANEL_SUBTLE_BACKGROUND, false, false);
                for (String step : tracedMessage.getAgentSteps()) {
                    document.insertString(document.getLength(), step + "\n\n", normal);
                }
            }
            SimpleAttributeSet pathStyle = databaseTraceStyle(MUTED_TEXT_COLOR,
                    PANEL_SUBTLE_BACKGROUND, false, false);
            document.insertString(document.getLength(), "错误日志：\n" + errorLogger.getLogFile().getAbsolutePath(),
                    pathStyle);
        } catch (BadLocationException ex) {
            databaseTraceArea.setText("操作过程显示失败：" + ex.getMessage());
        }
        databaseTraceArea.setCaretPosition(0);
    }

    private void appendDatabaseTraceBlock(StyledDocument document, AgentTraceStep step)
            throws BadLocationException {
        String action = step.getAction() == null ? "" : step.getAction();
        String lower = action.toLowerCase(java.util.Locale.ENGLISH);
        boolean sql = "databasesql".equals(lower);
        boolean failure = lower.contains("failed") || lower.contains("error") || lower.contains("rejected");
        boolean result = "databaseresult".equals(lower);
        Color accent = failure ? new Color(185, 28, 28)
                : sql ? new Color(29, 78, 216)
                : result ? new Color(21, 128, 61) : new Color(71, 85, 105);
        Color background = failure ? new Color(254, 242, 242)
                : sql ? new Color(231, 237, 246)
                : result ? new Color(240, 253, 244) : PANEL_SUBTLE_BACKGROUND;
        String title = failure ? "执行错误" : sql ? "SQL 语句" : result ? "查询结果" : readableDatabaseAction(action);
        SimpleAttributeSet heading = databaseTraceStyle(accent, background, true, false);
        SimpleAttributeSet body = databaseTraceStyle(TEXT_COLOR, background, false, sql || failure);
        document.insertString(document.getLength(), title + "\n", heading);
        String input = step.getInputSummary() == null ? "" : step.getInputSummary().trim();
        String output = step.getResultSummary() == null ? "" : step.getResultSummary().trim();
        if (failure && input.length() > 0) {
            document.insertString(document.getLength(), "SQL：\n" + input + "\n", body);
        } else if (input.length() > 0 && !"未执行".equals(input)) {
            document.insertString(document.getLength(), input + "\n", body);
        }
        if (output.length() > 0) {
            document.insertString(document.getLength(), output + "\n", body);
        }
        document.insertString(document.getLength(), "\n", body);
    }

    private SimpleAttributeSet databaseTraceStyle(Color foreground, Color background,
                                                  boolean bold, boolean monospace) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setForeground(style, foreground);
        StyleConstants.setBackground(style, background);
        StyleConstants.setBold(style, bold);
        StyleConstants.setFontSize(style, Math.round(uiFontSize(13)));
        if (monospace) {
            StyleConstants.setFontFamily(style, Font.MONOSPACED);
        }
        StyleConstants.setSpaceAbove(style, 3f);
        StyleConstants.setSpaceBelow(style, 3f);
        StyleConstants.setLeftIndent(style, 5f);
        StyleConstants.setRightIndent(style, 5f);
        return style;
    }

    private String readableDatabaseAction(String action) {
        if ("databaseConnection".equals(action)) return "连接状态";
        if ("databaseCatalogLocal".equals(action)) return "本地表名索引";
        if ("databaseModelInput".equals(action)) return "发送给模型的内容";
        if ("databaseColumnsLocal".equals(action)) return "按需字段结构";
        if ("databaseValidate".equals(action)) return "安全校验";
        if ("databaseQuery".equals(action)) return "执行完成";
        if ("databaseConnectionTest".equals(action)) return "连接测试";
        if ("databaseMetadata".equals(action)) return "结构概况";
        return action.length() == 0 ? "操作步骤" : action;
    }

    private String buildDatabaseConversationContext() {
        if (databaseConversationMessages.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        builder.append("数据库会话状态（由本地真实工具记录生成；优先级高于旧对话文字）：\n")
                .append(databaseSessionState == null || databaseSessionState.isEmpty()
                        ? buildDatabaseSessionState() : databaseSessionState.toPromptText()).append("\n\n");
        if (!databaseConversationSummary.trim().isEmpty() || !compactedContext(true).isEmpty()) {
            builder.append("已压缩的历史任务摘要（仅用于理解追问，不可替代上述本地状态）：\n")
                    .append(contextSummary(databaseConversationSummary.trim(), databaseConversationMessages, contextCheckpoint(true), true)).append("\n\n");
        }
        builder.append("最近用户意图（最新一条优先，旧任务不可覆盖当前用户要求）：\n");
        int start = historyStart(databaseConversationMessages, contextCheckpoint(true));
        for (int i = start; i < databaseConversationMessages.size(); i++) {
            ConversationMessage message = databaseConversationMessages.get(i);
            if ("user".equals(message.getRole())) {
                builder.append("[用户] ").append(databaseContextExcerpt(message, 260)).append('\n');
            }
        }
        builder.append("\n最近助手结论（仅供理解追问；不可替代真实查询）：\n");
        int assistantCount = 0;
        for (int i = databaseConversationMessages.size() - 1; i >= start && assistantCount < 2; i--) {
            ConversationMessage message = databaseConversationMessages.get(i);
            if (!"user".equals(message.getRole())) {
                builder.append("[助手] ").append(databaseContextExcerpt(message, 180)).append('\n');
                assistantCount++;
            }
        }
        return ContextBudgeter.fit(builder.toString(), config.getMaxContextChars());
    }

    private String buildDatabaseSessionState() {
        for (int i = databaseConversationMessages.size() - 1; i >= 0; i--) {
            List<AgentTraceStep> trace = databaseConversationMessages.get(i).getAgentTrace();
            for (int j = trace.size() - 1; j >= 0; j--) {
                AgentTraceStep step = trace.get(j);
                if (!"databaseSql".equals(step.getAction())) {
                    continue;
                }
                String sql = step.getResultSummary() == null ? "" : step.getResultSummary().trim();
                Matcher matcher = Pattern.compile("(?i)\\bFROM\\s+([A-Z0-9_$#]+)").matcher(sql);
                if (!matcher.find()) {
                    continue;
                }
                String table = matcher.group(1).toUpperCase(java.util.Locale.ENGLISH);
                if ("USER_TABLES".equals(table) || "ALL_TABLES".equals(table)
                        || "DBA_TABLES".equals(table) || "USER_VIEWS".equals(table)) {
                    continue;
                }
                return "FOCUS_TABLE=" + table + "\nLAST_RESULT_KIND="
                        + (sql.toUpperCase(java.util.Locale.ENGLISH).contains("COUNT(") ? "COUNT" : "DATA")
                        + "\nLAST_READ_SQL=" + oneLine(sql, 1200)
                        + "\n导出规则：若用户要求导出/保存这张表的数据，必须导出表明细，不能导出 COUNT 数字。";
            }
        }
        return "FOCUS_TABLE=\nLAST_RESULT_KIND=UNKNOWN\n尚未找到可延续的数据对象；需要先读取真实数据库。";
    }

    private DatabaseSessionState recoverDatabaseSessionState() {
        DatabaseSessionState recovered = new DatabaseSessionState();
        for (ConversationMessage message : databaseConversationMessages) {
            if ("user".equals(message.getRole())) {
                recovered.beginUserGoal(message.getContent());
            } else {
                recovered.recordTrace(message.getAgentTrace());
                recovered.recordAssistantConclusion(message.getContent());
            }
        }
        return recovered;
    }

    private String buildDatabaseRollingSummary() {
        if (databaseConversationMessages.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        int start = Math.max(0, databaseConversationMessages.size() - 20);
        for (int i = start; i < databaseConversationMessages.size(); i++) {
            ConversationMessage message = databaseConversationMessages.get(i);
            builder.append("- ").append("user".equals(message.getRole()) ? "用户问题：" : "数据库助手：")
                    .append(databaseContextExcerpt(message, 180)).append('\n');
        }
        String summary = builder.toString();
        return summary.length() > 5000 ? summary.substring(summary.length() - 5000) : summary;
    }

    private String databaseContextExcerpt(ConversationMessage message, int maximum) {
        String content = message == null || message.getContent() == null ? "" : message.getContent();
        if (!"user".equals(message.getRole()) && content.startsWith("当前账号可见 ")) {
            return "已向用户展示数据库对象概览；后续不得重复列出完整表目录。";
        }
        int sqlMarker = content.indexOf("执行的 SQL：");
        if (!"user".equals(message.getRole()) && sqlMarker >= 0) {
            content = content.substring(0, sqlMarker).trim() + "（SQL 与原始结果仅保留在本地操作记录。）";
        }
        return oneLine(content, maximum);
    }

    private void updateTraceArea() {
        if (traceArea == null) {
            return;
        }
        ConversationMessage tracedMessage = null;
        for (int i = conversationMessages.size() - 1; i >= 0; i--) {
            ConversationMessage message = conversationMessages.get(i);
            if (!message.getAgentTrace().isEmpty() || !message.getAgentSteps().isEmpty()) {
                tracedMessage = message;
                break;
            }
        }
        if (tracedMessage == null) {
            renderMarkdown(traceArea, "暂无工具轨迹。");
            traceArea.setCaretPosition(0);
            return;
        }
        StringBuilder builder = new StringBuilder();
        if (!tracedMessage.getAgentTrace().isEmpty()) {
            for (AgentTraceStep step : tracedMessage.getAgentTrace()) {
                builder.append(step.toDisplayText()).append('\n');
            }
        } else {
            for (String step : tracedMessage.getAgentSteps()) {
                builder.append(step).append('\n');
            }
        }
        renderMarkdown(traceArea, builder.toString());
        traceArea.setCaretPosition(0);
    }

    private String oneLine(String text, int maxLength) {
        String value = text == null ? "" : text.replace('\n', ' ').trim();
        if (value.length() > maxLength) {
            return value.substring(0, maxLength) + "...";
        }
        return value;
    }

    private String buildConversationContext() {
        if (conversationMessages.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        if (!conversationSummary.trim().isEmpty() || !compactedContext(false).isEmpty()) {
            builder.append("项目对话滚动摘要：\n").append(contextSummary(conversationSummary.trim(), conversationMessages, contextCheckpoint(false), false)).append("\n\n");
        }
        builder.append("最近对话：\n");
        int start = historyStart(conversationMessages, contextCheckpoint(false));
        for (int i = start; i < conversationMessages.size(); i++) {
            ConversationMessage message = conversationMessages.get(i);
            builder.append("[").append("user".equals(message.getRole()) ? "用户" : "AI").append("] ");
            String content = message.getContent() == null ? "" : message.getContent().replace('\n', ' ');
            if (content.length() > 500) {
                content = content.substring(0, 500) + "...";
            }
            builder.append(content).append('\n');
            if (!message.getSelectedPaths().isEmpty()) {
                builder.append("参考范围（未必已读）：").append(compactReferencePaths(message.getSelectedPaths())).append('\n');
            }
            if (!message.getChangedPaths().isEmpty()) {
                builder.append("修改文件：").append(message.getChangedPaths())
                        .append(message.isApplied() ? "（已应用）" : "（未应用）").append('\n');
            }
        }
        return ContextBudgeter.fit(builder.toString(), config.getMaxContextChars());
    }

    private String buildRollingConversationSummary() {
        if (conversationMessages.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        int start = Math.max(0, conversationMessages.size() - 20);
        for (int i = start; i < conversationMessages.size(); i++) {
            ConversationMessage message = conversationMessages.get(i);
            if ("user".equals(message.getRole())) {
                builder.append("- 用户目标：").append(oneLine(message.getContent(), 180)).append('\n');
            } else if (!message.getChangedPaths().isEmpty()) {
                builder.append("- AI 生成修改：").append(message.getChangedPaths())
                        .append(message.isApplied() ? "（已应用）" : "（未应用）").append('\n');
            } else if (message.getContent() != null && message.getContent().trim().length() > 0) {
                builder.append("- AI 回复：").append(oneLine(message.getContent(), 180)).append('\n');
            }
            if (!message.getSelectedPaths().isEmpty()) {
                builder.append("  参考范围（未必已读）：").append(compactReferencePaths(message.getSelectedPaths())).append('\n');
            }
        }
        String summary = builder.toString();
        if (summary.length() > 5000) {
            return summary.substring(summary.length() - 5000);
        }
        return summary;
    }

    private String compactReferencePaths(List<String> paths){
        StringBuilder out=new StringBuilder();int count=0;
        for(String path:paths){if(count>=8||out.length()+path.length()>1000)break;out.append(path).append("; ");count++;}
        return out+"[共"+paths.size()+"个候选，其余可通过listReferences/findFiles按需检索]";
    }
    private String shortStepList(List<String> steps) {
        List<String> result = new ArrayList<String>();
        int start = Math.max(0, steps.size() - 6);
        for (int i = start; i < steps.size(); i++) {
            result.add(oneLine(steps.get(i), 120));
        }
        return result.toString();
    }

    private List<String> agentStepDisplayList(ConversationMessage message) {
        List<String> steps = new ArrayList<String>();
        if (message == null) {
            return steps;
        }
        if (!message.getAgentTrace().isEmpty()) {
            for (AgentTraceStep traceStep : message.getAgentTrace()) {
                steps.add(traceStep.toDisplayText());
            }
            return steps;
        }
        steps.addAll(message.getAgentSteps());
        return steps;
    }

    private List<ConversationMessage> historyMessagesForPersistence() {
        List<ConversationMessage> savedMessages = new ArrayList<ConversationMessage>();
        for (ConversationMessage message : conversationMessages) {
            ConversationMessage saved = new ConversationMessage(message.getRole(), message.getContent(),
                    message.getTimestamp());
            saved.setSelectedPaths(new ArrayList<String>(message.getSelectedPaths()));
            saved.setChangedPaths(new ArrayList<String>(message.getChangedPaths()));
            saved.setApplied(message.isApplied());
            saved.setTaskStatus(message.getTaskStatus());
            saved.setTaskAction(message.getTaskAction());
            saved.setThinkingRequested(message.isThinkingRequested());
            saved.setThinkingContent(message.getThinkingContent());
            // Tool decisions are intentionally live-only and are not part of chat history.
            savedMessages.add(saved);
        }
        return savedMessages;
    }

    private void clearLoadedToolTrace(List<ConversationMessage> messages) {
        for (ConversationMessage message : messages) {
            message.setThinkingRunning(false);
            message.setAgentSteps(new ArrayList<String>());
            message.setAgentTrace(new ArrayList<AgentTraceStep>());
        }
    }

    private static class ProjectListCellRenderer extends JPanel implements ListCellRenderer<ProjectRecord> {
        private final JLabel nameLabel = new JLabel();
        private final JLabel pathLabel = new JLabel();
        private final JLabel timeLabel = new JLabel();
        private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm");

        private ProjectListCellRenderer() {
            super(new BorderLayout(8, 3));
            setOpaque(true);
            setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
            nameLabel.setFont(nameLabel.getFont().deriveFont(Font.BOLD, (float) UIScale.scale(15)));
            pathLabel.setFont(pathLabel.getFont().deriveFont(Font.PLAIN, (float) UIScale.scale(12)));
            timeLabel.setFont(timeLabel.getFont().deriveFont(Font.PLAIN, (float) UIScale.scale(12)));

            JPanel textPanel = new JPanel(new BorderLayout(0, 3));
            textPanel.setOpaque(false);
            textPanel.add(nameLabel, BorderLayout.NORTH);
            textPanel.add(pathLabel, BorderLayout.CENTER);
            add(textPanel, BorderLayout.CENTER);
            add(timeLabel, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends ProjectRecord> list, ProjectRecord value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            String name = value == null ? "未命名项目" : value.getName();
            String path = value == null ? "" : value.getPath();
            if (name == null || name.length() == 0) {
                name = path == null || path.length() == 0 ? "未命名项目" : new File(path).getName();
            }
            nameLabel.setText(name);
            pathLabel.setText(path == null ? "" : path);
            long openedAt = value == null ? 0L : value.getLastOpenedAt();
            timeLabel.setText(openedAt <= 0L ? "" : "最近打开 " + dateFormat.format(new Date(openedAt)));

            Color background = isSelected ? SELECTED_BACKGROUND : PANEL_BACKGROUND;
            Color border = isSelected ? PRIMARY_COLOR : BORDER_COLOR;
            setBackground(background);
            nameLabel.setForeground(TEXT_COLOR);
            pathLabel.setForeground(MUTED_TEXT_COLOR);
            timeLabel.setForeground(MUTED_TEXT_COLOR);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(border),
                    BorderFactory.createEmptyBorder(10, 12, 10, 12)));
            return this;
        }
    }

    private class ProjectTreeTransferHandler extends TransferHandler {
        @Override
        protected Transferable createTransferable(JComponent component) {
            FileNode node = selectedFileNode();
            if (node == null || projectRoot == null || node.getFile().equals(projectRoot)) {
                return null;
            }
            List<File> files = new ArrayList<File>();
            files.add(node.getFile());
            return new FileListTransferable(files);
        }

        @Override
        public int getSourceActions(JComponent component) {
            return COPY_OR_MOVE;
        }

        @Override
        public boolean canImport(TransferSupport support) {
            if (!support.isDrop() || projectRoot == null
                    || !support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                return false;
            }
            JTree.DropLocation dropLocation = (JTree.DropLocation) support.getDropLocation();
            TreePath path = dropLocation.getPath();
            FileNode targetNode = nodeFromPath(path);
            support.setDropAction(support.getTransferable() instanceof FileListTransferable?MOVE:COPY);
            return generateButton.isEnabled();
        }

        @Override
        public boolean importData(TransferSupport support) {
            if (!canImport(support)) {
                return false;
            }
            try {
                JTree.DropLocation dropLocation = (JTree.DropLocation) support.getDropLocation();
                FileNode targetNode = nodeFromPath(dropLocation.getPath());
                File destination = targetNode == null ? projectRoot : (targetNode.isDirectory() ? targetNode.getFile() : targetNode.getFile().getParentFile());
                @SuppressWarnings("unchecked")
                List<File> files = (List<File>) support.getTransferable()
                        .getTransferData(DataFlavor.javaFileListFlavor);
                for (File file : files) {
                    boolean internal = support.getTransferable() instanceof FileListTransferable;
                    if (!internal && new File(destination, file.getName()).exists()
                            && JOptionPane.showConfirmDialog(MainFrame.this, "已存在同名文件：" + file.getName() + "。是否保留两份（自动改名）？", "文件重名", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) continue;
                    File moved = internal ? projectFileService.moveToDirectory(projectRoot, file, destination)
                            : projectFileService.importFile(projectRoot, file, destination);
                    auditLogger.log("file_drag_moved", "path=" + projectRoot.toURI().relativize(moved.toURI()).getPath());
                }
                setStatus("拖拽导入完成（外部文件仅复制，原文件保留）");
                refreshProject();
                return true;
            } catch (Exception ex) {
                showError("拖拽移动失败", ex);
                return false;
            }
        }
    }

    private FileNode nodeFromPath(TreePath path) {
        if (path == null) {
            return null;
        }
        Object component = path.getLastPathComponent();
        if (!(component instanceof DefaultMutableTreeNode)) {
            return null;
        }
        Object userObject = ((DefaultMutableTreeNode) component).getUserObject();
        return userObject instanceof FileNode ? (FileNode) userObject : null;
    }

    private static class FileListTransferable implements Transferable {
        private final List<File> files;

        private FileListTransferable(List<File> files) {
            this.files = files;
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.javaFileListFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.javaFileListFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException, IOException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return files;
        }
    }
}
