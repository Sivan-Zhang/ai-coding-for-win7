package com.company.aicoding.ui;

import com.company.aicoding.model.SelectedFile;
import com.company.aicoding.project.FileContextReader;
import com.company.aicoding.project.FileNode;
import com.company.aicoding.project.ProjectFileTypes;
import com.formdev.flatlaf.util.UIScale;
import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Per-conversation drafts. Copies never enter the project or its persistent selection. */
public final class MessageAttachmentTray extends JPanel {
    private final Map<String, List<File>> drafts = new HashMap<String, List<File>>();
    private String scope = "initial";
    private boolean busy;
    private boolean importing;
    private final JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 3));
    private final JLabel status = new JLabel("仅随本次消息发送");
    private final File storageRoot;
    private final Map<File, Icon> previews = new HashMap<File, Icon>();
    private static final long MAX_FILE = 20L * 1024 * 1024;
    private static final long MAX_TOTAL = 40L * 1024 * 1024;

    public MessageAttachmentTray() {
        this(new File(System.getProperty("user.home"), ".ai-coding-client/message-attachments"));
    }

    MessageAttachmentTray(File storageRoot) {
        super(new BorderLayout(6, 2));
        this.storageRoot = storageRoot;
        setOpaque(false);
        chips.setOpaque(false);
        JScrollPane scroll = new JScrollPane(chips);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.setPreferredSize(new Dimension(0, UIScale.scale(62)));
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        status.setForeground(new Color(100, 116, 139));
        add(status, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        refresh();
    }

    public void setScope(String value) { scope = value == null ? "initial" : value; refresh(); }
    public void setBusy(boolean value) { busy = value; refresh(); }
    public boolean isImporting() { return importing; }
    public List<File> snapshot() { return new ArrayList<File>(pending()); }
    public String getScope() { return scope; }
    /** Removes chips on send; the caller keeps the files for the in-flight request. */
    public List<File> takeForSend() {
        List<File> sent = snapshot();
        pending().clear();
        refresh();
        return sent;
    }
    /** Restore only to the originating conversation, without duplicating newly added files. */
    public void restore(String originalScope, List<File> sent) {
        List<File> draft = drafts.get(originalScope);
        if (draft == null) { draft = new ArrayList<File>(); drafts.put(originalScope, draft); }
        for (File file : sent) if (!draft.contains(file)) draft.add(file);
        refresh();
    }
    private List<File> pending() {
        if (!drafts.containsKey(scope)) drafts.put(scope, new ArrayList<File>());
        return drafts.get(scope);
    }
    public void consume(List<File> sent) {
        for (List<File> draft : drafts.values()) draft.removeAll(sent);
        refresh();
    }
    public static List<String> names(List<File> files) {
        List<String> names = new ArrayList<String>();
        for (File file : files) names.add("本次附件：" + file.getName());
        return names;
    }

    public static List<SelectedFile> read(List<File> files, long maxFileBytes, long maxTotalBytes) throws IOException {
        List<SelectedFile> result = new ArrayList<SelectedFile>();
        long total = 0;
        for (File file : files) {
            if (!file.isFile()) throw new IOException("附件已不存在，请重新添加：" + file.getName());
            List<FileNode> nodes = Collections.singletonList(new FileNode(file, file.getName(), false));
            List<SelectedFile> parsed = new FileContextReader(file.getParentFile(), maxFileBytes, maxTotalBytes).readSelectedFiles(nodes);
            if (parsed.isEmpty()) throw new IOException("暂不支持读取此附件：" + file.getName());
            SelectedFile selected = parsed.get(0);
            total += selected.getContent().getBytes("UTF-8").length;
            result.add(new SelectedFile(file, file.getName(), selected.getContent(), selected.getCharsetName(), selected.hasUtf8Bom(), false, true));
        }
        return result;
    }

    public void chooseFiles() {
        if (busy || importing) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("添加本次消息附件");
        chooser.setMultiSelectionEnabled(true);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) addFiles(Arrays.asList(chooser.getSelectedFiles()));
    }

    public boolean addImage(java.awt.image.BufferedImage image) { if (busy || importing || pending().size() >= 8) return false; importItems(java.util.Collections.<File>emptyList(), image); return true; }

    public void addFiles(List<File> files) { importItems(new ArrayList<File>(files), null); }

    boolean addWebText(String text) throws IOException {
        if (busy || importing || pending().size() >= 8) return false;
        Files.createDirectories(storageRoot.toPath());
        java.nio.file.Path directory = Files.createTempDirectory(storageRoot.toPath(), "web-");
        File file = directory.resolve("网页资料.txt").toFile();
        Files.write(file.toPath(), text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        pending().add(file);
        refresh();
        return true;
    }

    private void importItems(final List<File> sources, final Image image) {
        if (busy || importing) return;
        final List<File> destination = pending();
        final int count = destination.size() + sources.size() + (image == null ? 0 : 1);
        if (count > 8) { error("每条消息最多添加 8 个附件。"); return; }
        importing = true;
        refresh();
        new SwingWorker<List<File>, Void>() {
            private final Map<File, Icon> loadedPreviews = new HashMap<File, Icon>();
            protected List<File> doInBackground() throws Exception {
                long total = 0;
                for (File file : destination) if (ProjectFileTypes.isImage(file)) total += file.length();
                for (File file : sources) {
                    if (!file.isFile()) throw new IOException("请添加文件，暂不支持文件夹。");
                    if (!ProjectFileTypes.isSupportedContextFile(file)) throw new IOException("暂不支持识别此类附件：" + file.getName());
                    if (ProjectFileTypes.isImage(file) && file.length() > MAX_FILE) throw new IOException("图片传输保护：单张图片不能超过 20 MB：" + file.getName());
                    if (ProjectFileTypes.isImage(file)) total += file.length();
                }
                if (total > MAX_TOTAL) throw new IOException("图片传输保护：本条消息图片合计不能超过 40 MB。");
                File root = storageRoot;
                Files.createDirectories(root.toPath());
                List<File> copied = new ArrayList<File>();
                for (File source : sources) {
                    File directory = Files.createTempDirectory(root.toPath(), "file-").toFile();
                    File target = new File(directory, source.getName());
                    Files.copy(source.toPath(), target.toPath());
                    copied.add(target);
                }
                if (image != null) {
                    int width = image.getWidth(null), height = image.getHeight(null);
                    if (width <= 0 || height <= 0 || (long) width * height > 40000000L) throw new IOException("无法读取截图，或图片像素过大，请改为添加图片文件。");
                    BufferedImage png = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = png.createGraphics();
                    try { g.drawImage(image, 0, 0, null); } finally { g.dispose(); }
                    File directory = Files.createTempDirectory(root.toPath(), "image-").toFile();
                    File target = new File(directory, "截图-" + System.currentTimeMillis() + ".png");
                    if (!ImageIO.write(png, "png", target)) throw new IOException("截图保存失败。");
                    if (target.length() > MAX_FILE || total + target.length() > MAX_TOTAL) throw new IOException("截图文件过大，请缩小后重试。");
                    copied.add(target);
                }
                for (File file : copied) {
                    Icon icon = thumbnail(file);
                    if (icon != null) loadedPreviews.put(file, icon);
                }
                return copied;
            }
            protected void done() {
                try { destination.addAll(get()); previews.putAll(loadedPreviews); }
                catch (Exception ex) { Throwable cause = ex.getCause() == null ? ex : ex.getCause(); error(cause.getMessage()); }
                finally { importing = false; refresh(); }
            }
        }.execute();
    }

    private void error(String message) { JOptionPane.showMessageDialog(this, message, "添加附件", JOptionPane.WARNING_MESSAGE); }
    private Icon thumbnail(File file) {
        if (!ProjectFileTypes.isImage(file)) return null;
        try (javax.imageio.stream.ImageInputStream input = ImageIO.createImageInputStream(file)) {
            Iterator<javax.imageio.ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return null;
            javax.imageio.ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                javax.imageio.ImageReadParam param = reader.getDefaultReadParam();
                int step = Math.max(1, Math.max(reader.getWidth(0), reader.getHeight(0)) / 64);
                param.setSourceSubsampling(step, step, 0, 0);
                BufferedImage decoded = reader.read(0, param);
                int size = UIScale.scale(30);
                double ratio = (double) size / Math.max(decoded.getWidth(), decoded.getHeight());
                return new ImageIcon(decoded.getScaledInstance(Math.max(1, (int) (decoded.getWidth() * ratio)), Math.max(1, (int) (decoded.getHeight() * ratio)), Image.SCALE_SMOOTH));
            } finally { reader.dispose(); }
        } catch (IOException ex) { return null; }
    }
    private void refresh() {
        chips.removeAll();
        for (final File file : pending()) {
            JPanel chip = new JPanel(new BorderLayout(6, 0));
            chip.setBackground(new Color(241, 245, 249));
            chip.setBorder(BorderFactory.createCompoundBorder(new WorkspaceBorder(), BorderFactory.createEmptyBorder(6, 8, 6, 4)));
            JLabel name = new JLabel(file.getName().length() > 24 ? file.getName().substring(0, 21) + "…" : file.getName());
            Icon preview = previews.get(file);
            name.setIcon(preview == null ? UIManager.getIcon("FileView.fileIcon") : preview);
            name.setToolTipText(file.getName() + " · " + Math.max(1, file.length() / 1024) + " KB");
            JButton remove = new JButton("×");
            remove.setToolTipText("移除本次附件");
            remove.setMargin(new Insets(0, 5, 0, 5));
            remove.setBorderPainted(false);
            remove.setContentAreaFilled(false);
            remove.setEnabled(!busy && !importing);
            remove.addActionListener(e -> { pending().remove(file); refresh(); });
            chip.add(name, BorderLayout.CENTER);
            chip.add(remove, BorderLayout.EAST);
            chips.add(chip);
        }
        status.setText(importing ? "正在准备附件，请稍候…" : "本次附件 · 发送后清空，失败或中断后恢复");
        setVisible(importing || !pending().isEmpty());
        revalidate();
        repaint();
    }

    public TransferHandler handler(final TransferHandler textHandler) {
        return new TransferHandler() {
            private boolean attachment(TransferSupport support) {
                return attachmentFlavors(support.getDataFlavors());
            }
            public boolean canImport(TransferSupport support) {
                return attachment(support) ? !busy && !importing : textHandler != null && textHandler.canImport(support);
            }
            public boolean canImport(JComponent component, DataFlavor[] flavors) {
                if (attachmentFlavors(flavors)) return !busy && !importing;
                return textHandler != null && textHandler.canImport(component, flavors);
            }
            public boolean importData(JComponent component, Transferable transferable) {
                return importData(new TransferSupport(component, transferable));
            }
            public boolean importData(TransferSupport support) {
                if (!attachment(support)) return textHandler != null && textHandler.importData(support);
                if (!canImport(support)) return false;
                try {
                    if (support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        @SuppressWarnings("unchecked") List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                        addFiles(files);
                    } else importItems(Collections.<File>emptyList(), (Image) support.getTransferable().getTransferData(DataFlavor.imageFlavor));
                    return true;
                } catch (Exception ex) { error(ex.getMessage()); return false; }
            }
            public void exportToClipboard(JComponent c, Clipboard clipboard, int action) {
                if (textHandler != null) textHandler.exportToClipboard(c, clipboard, action);
            }
            public int getSourceActions(JComponent c) { return textHandler == null ? NONE : textHandler.getSourceActions(c); }
        };
    }
    private static boolean attachmentFlavors(DataFlavor[] flavors) {
        boolean image=false,text=false;
        for(DataFlavor flavor:flavors){
            if(DataFlavor.javaFileListFlavor.equals(flavor))return true;
            if(DataFlavor.imageFlavor.equals(flavor))image=true;
            if(DataFlavor.stringFlavor.equals(flavor)||flavor.isFlavorTextType())text=true;
        }
        // Office publishes a bitmap alongside its text/table representation.
        // Only a pure image should be interpreted as a screenshot attachment.
        return image&&!text;
    }
}
