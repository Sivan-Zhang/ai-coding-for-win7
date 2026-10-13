package com.company.aicoding.ui;

import com.company.aicoding.project.EditableFile;
import com.company.aicoding.project.ProjectFileService;
import com.formdev.flatlaf.util.UIScale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;

public class FileEditorDialog extends JDialog {
    private final ProjectFileService fileService;
    private final File projectRoot;
    private final EditableFile editableFile;
    private final FoldableCodePane editorArea = new FoldableCodePane();

    private boolean saved;

    public FileEditorDialog(JFrame owner, ProjectFileService fileService, File projectRoot, EditableFile editableFile) {
        super(owner, "编辑文件 - " + editableFile.getRelativePath(), false);
        this.fileService = fileService;
        this.projectRoot = projectRoot;
        this.editableFile = editableFile;
        initUi();
    }

    private void initUi() {
        setSize(900, 680);
        setLocationRelativeTo(getOwner());

        JLabel pathLabel = new JLabel(editableFile.getRelativePath()
                + "    [" + editableFile.getCharsetName() + (editableFile.hasUtf8Bom() ? ", UTF-8 BOM" : "") + "]");
        pathLabel.setBorder(BorderFactory.createEmptyBorder(8, 10, 6, 10));

        editorArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, UIScale.scale(13)));
        editorArea.setSyntaxPath(editableFile.getRelativePath());
        editorArea.setText(editableFile.getContent());
        editorArea.setCaretPosition(0);
        TextEditingActions.install(editorArea);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton closeButton = new JButton("关闭");
        closeButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        JButton saveButton = new JButton("保存");
        saveButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                save();
            }
        });
        buttons.add(closeButton);
        buttons.add(saveButton);

        add(pathLabel, BorderLayout.NORTH);
        add(editorArea.createScrollPane(), BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
    }

    private void save() {
        try {
            fileService.saveEditableFile(projectRoot, editableFile, editorArea.getSourceText());
            saved = true;
            JOptionPane.showMessageDialog(this, "保存完成。");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "保存失败", JOptionPane.ERROR_MESSAGE);
        }
    }

    public boolean isSaved() {
        return saved;
    }
}
