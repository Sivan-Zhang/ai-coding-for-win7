package com.company.aicoding.ui;

import com.formdev.flatlaf.util.UIScale;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;

import java.io.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;

final class WebCaptureDialog {
    private static final int MAX_CHARS = 60_000;

    static void show(Window owner, MessageAttachmentTray attachments, long maxAttachmentBytes, int maxContextChars) {
        JDialog dialog = new JDialog(owner, "导入当前网页", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel panel = new JPanel(new BorderLayout(0, UIScale.scale(10)));
        panel.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        JPanel instructions = new JPanel(new BorderLayout(0, UIScale.scale(6)));
        JLabel status = new JLabel("正在读取最近使用的浏览器标签页…");
        instructions.add(status, BorderLayout.NORTH);
        instructions.add(new JLabel("自动读取失败时，可在浏览器复制正文，然后在下方预览框按 Ctrl+V 粘贴。"), BorderLayout.SOUTH);
        panel.add(instructions, BorderLayout.NORTH);

        JTextArea content = new JTextArea(17, 54);
        content.setLineWrap(true);
        content.setWrapStyleWord(true);
        content.getAccessibleContext().setAccessibleName("网页提取内容预览");
        panel.add(new JScrollPane(content), BorderLayout.CENTER);
        JPanel controls = new JPanel(new BorderLayout(0, UIScale.scale(8)));
        JPanel transfer = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton automatic = new JButton("重新提取");
        Runnable extract = () -> {
            String original = content.getText();
            automatic.setEnabled(false);
            status.setText("正在读取最近使用的浏览器标签页…");
            new SwingWorker<String, Void>() {
                @Override protected String doInBackground() throws IOException {
                    return BrowserDocumentCapture.readActiveTab();
                }

                @Override protected void done() {
                    if (!dialog.isDisplayable()) return;
                    automatic.setEnabled(true);
                    try {
                        String captured = get();
                        if (!content.getText().equals(original)) {
                            status.setText("预览内容已编辑。点「重新提取」可重新读取。");
                            return;
                        }
                        content.setText(captured);
                        content.setCaretPosition(0);
                        status.setText("已提取当前标签页文字");
                    } catch (Exception failure) {
                        Throwable cause = failure.getCause() == null ? failure : failure.getCause();
                        status.setText(cause instanceof IOException ? cause.getMessage() : "自动提取失败，请确认正文已加载后重试。");
                    }
                }
            }.execute();
        };
        automatic.addActionListener(event -> extract.run());
        transfer.add(automatic);
        controls.add(transfer, BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton save = new JButton("另存为文本…");
        save.addActionListener(event -> {
            try {
                saveText(dialog, validated(content.getText()));
            } catch (IOException failure) {
                showError(dialog, failure.getMessage());
            }
        });
        JButton attach = new JButton("加入本次消息");
        attach.addActionListener(event -> {
            try {
                String text = validated(content.getText());
                int bytes = text.getBytes(StandardCharsets.UTF_8).length;
                if (maxAttachmentBytes > 0 && bytes > maxAttachmentBytes) {
                    throw new IOException("网页内容超过本次附件上限，请保留有关段落或分段导入。");
                }
                if (maxContextChars > 0 && text.length() > maxContextChars) {
                    throw new IOException("网页内容超出模型单次读取范围。可另存完整文本，再分段加入对话。");
                }
                if (attachments.addWebText(text)) dialog.dispose();
                else showError(dialog, "当前无法添加附件。请等待任务结束或移除已有附件。");
            } catch (IOException failure) {
                showError(dialog, failure.getMessage());
            }
        });
        actions.add(save);
        actions.add(attach);
        controls.add(actions, BorderLayout.EAST);
        panel.add(controls, BorderLayout.SOUTH);
        dialog.setContentPane(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        SwingUtilities.invokeLater(extract);
        dialog.setVisible(true);
    }

    private static String validated(String text) throws IOException {
        if (text.trim().isEmpty()) throw new IOException("请先提取需要整理的网页文字。");
        if (text.length() > MAX_CHARS) throw new IOException("一次最多采集 60,000 字符，请选中一段后重新复制。");
        return text;
    }

    private static void saveText(Component owner, String text) throws IOException {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("网页资料.txt"));
        chooser.setFileFilter(new FileNameExtensionFilter("UTF-8 文本", "txt"));
        if (chooser.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION) return;
        File destination = chooser.getSelectedFile();
        if (!destination.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) {
            destination = new File(destination.getParentFile(), destination.getName() + ".txt");
        }
        try {
            Files.write(destination.toPath(), text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
        } catch (java.nio.file.FileAlreadyExistsException exists) {
            throw new IOException("同名文件已存在，请换一个文件名。");
        }
        JOptionPane.showMessageDialog(owner, "网页文字已保存。");
    }

    private static void showError(Component owner, String message) {
        JOptionPane.showMessageDialog(owner, message, "导入当前网页", JOptionPane.WARNING_MESSAGE);
    }
}
