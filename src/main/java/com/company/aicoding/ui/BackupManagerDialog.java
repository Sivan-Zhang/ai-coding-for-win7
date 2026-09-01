package com.company.aicoding.ui;

import com.company.aicoding.apply.BackupEntry;
import com.company.aicoding.apply.BackupService;
import com.company.aicoding.log.AuditLogger;
import com.company.aicoding.log.ErrorLogger;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.util.List;

public class BackupManagerDialog extends JDialog {
    private final BackupService backupService;
    private final File projectRoot;
    private final AuditLogger auditLogger = AuditLogger.getDefault();
    private final ErrorLogger errorLogger = ErrorLogger.getDefault();
    private final DefaultListModel<BackupEntry> listModel = new DefaultListModel<BackupEntry>();
    private final JList<BackupEntry> backupList = new JList<BackupEntry>(listModel);
    private final JLabel statusLabel = new JLabel("正在加载备份…");
    private JButton refreshButton;
    private JButton restoreButton;
    private SwingWorker<List<BackupEntry>, Void> loadWorker;
    private boolean restored;

    public BackupManagerDialog(JFrame owner, BackupService backupService, File projectRoot) {
        super(owner, "备份管理", true);
        this.backupService = backupService;
        this.projectRoot = projectRoot;
        initUi();
        loadBackupsAsync();
    }

    private void initUi() {
        JPanel main = new JPanel(new BorderLayout(8, 8));
        main.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel content = new JPanel(new BorderLayout(0, 6));
        content.add(statusLabel, BorderLayout.NORTH);
        content.add(new JScrollPane(backupList), BorderLayout.CENTER);
        main.add(content, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        refreshButton = new JButton("刷新");
        refreshButton.addActionListener(e -> loadBackupsAsync());
        restoreButton = new JButton("恢复选中备份");
        restoreButton.addActionListener(e -> restoreSelected());
        JButton closeButton = new JButton("关闭");
        closeButton.addActionListener(e -> dispose());

        buttons.add(refreshButton);
        buttons.add(restoreButton);
        buttons.add(closeButton);
        main.add(buttons, BorderLayout.SOUTH);

        add(main);
        setSize(720, 420);
        setLocationRelativeTo(getOwner());
    }

    private void loadBackupsAsync() {
        if (loadWorker != null && !loadWorker.isDone()) {
            return;
        }
        statusLabel.setText("正在后台扫描备份，窗口可以继续操作…");
        refreshButton.setEnabled(false);
        restoreButton.setEnabled(false);
        loadWorker = new SwingWorker<List<BackupEntry>, Void>() {
            @Override
            protected List<BackupEntry> doInBackground() throws Exception {
                return backupService.findBackups(projectRoot);
            }

            @Override
            protected void done() {
                try {
                    List<BackupEntry> backups = get();
                    listModel.clear();
                    for (BackupEntry backup : backups) {
                        listModel.addElement(backup);
                    }
                    statusLabel.setText(backups.isEmpty()
                            ? "当前项目没有可恢复的备份。"
                            : "已找到 " + backups.size() + " 个备份，按时间从新到旧排列。");
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    errorLogger.log("加载备份失败", cause);
                    statusLabel.setText("备份加载失败，详情已写入错误日志。");
                    JOptionPane.showMessageDialog(BackupManagerDialog.this,
                            cause.getMessage(), "加载备份失败", JOptionPane.ERROR_MESSAGE);
                } finally {
                    refreshButton.setEnabled(true);
                    restoreButton.setEnabled(!listModel.isEmpty());
                }
            }
        };
        loadWorker.execute();
    }

    private void restoreSelected() {
        BackupEntry entry = backupList.getSelectedValue();
        if (entry == null) {
            JOptionPane.showMessageDialog(this, "请选择一个备份。");
            return;
        }

        int option = JOptionPane.showConfirmDialog(this,
                "确认把备份恢复到文件？\n" + entry.getRelativePath(),
                "恢复备份", JOptionPane.YES_NO_OPTION);
        if (option != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            backupService.restoreBackup(entry);
            restored = true;
            auditLogger.log("backup_manager_restore_selected", "path=" + entry.getRelativePath()
                    + " backup=" + entry.getBackupFile().getName());
            JOptionPane.showMessageDialog(this, "已恢复：" + entry.getRelativePath());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "恢复失败", JOptionPane.ERROR_MESSAGE);
        }
    }

    public boolean isRestored() {
        return restored;
    }
}
