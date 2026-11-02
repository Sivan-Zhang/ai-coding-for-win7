package com.company.aicoding.ui;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.project.FileNode;
import com.company.aicoding.project.ProjectScanner;
import com.company.aicoding.session.ConversationMessage;
import javax.swing.*;
import java.io.File;
import java.lang.reflect.*;
import java.nio.file.Files;
import java.util.*;
import java.awt.datatransfer.*;

/** Run manually in a fresh JVM with an isolated user.home; never uses production projects. */
public final class UiReleaseSmoke {
    private static Object field(Object target, String name) throws Exception {
        Field field = MainFrame.class.getDeclaredField(name); field.setAccessible(true); return field.get(target);
    }
    private static Object call(Object target, String name, Class<?>[] types, Object... args) throws Exception {
        Method method = MainFrame.class.getDeclaredMethod(name, types); method.setAccessible(true); return method.invoke(target, args);
    }
    private static void layoutTree(java.awt.Container container) {
        container.doLayout();
        for (java.awt.Component child : container.getComponents()) if (child instanceof java.awt.Container) layoutTree((java.awt.Container) child);
    }
    private static void render(JPanel panel, File target) throws Exception {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(panel.getWidth(), panel.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = image.createGraphics();
        panel.printAll(g); g.dispose();
        javax.imageio.ImageIO.write(image, "png", target);
    }
    public static void main(String[] args) throws Exception {
        final java.util.List<String> requests = new java.util.concurrent.CopyOnWriteArrayList<String>();
        final java.util.concurrent.atomic.AtomicBoolean documentMode=new java.util.concurrent.atomic.AtomicBoolean();
        final java.util.concurrent.atomic.AtomicInteger documentChunks=new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.CountDownLatch resumeGeneration=new java.util.concurrent.CountDownLatch(1);
        final com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[4096]; int n;
            while ((n = exchange.getRequestBody().read(buffer)) != -1) body.write(buffer, 0, n);
            String payload=new String(body.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);requests.add(payload);
            String content="你好，我可以帮助你。";
            if(documentMode.get()){
                if(payload.contains("制定不超过600字"))content="第一章背景，第二章方案，第三章结论";
                else {
                    int chunk=documentChunks.incrementAndGet();
                    if(chunk==2)try{resumeGeneration.await(10,java.util.concurrent.TimeUnit.SECONDS);}catch(InterruptedException ex){Thread.currentThread().interrupt();}
                    char[] text=new char[chunk==1?1500:4500];java.util.Arrays.fill(text,chunk==1?'文':'后');content=new String(text);
                }
            }
            byte[] response = ("{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\""+content+"\"}}]}").getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response); exchange.close();
        });
        server.start();
        final File project = new File(System.getProperty("user.home"), "project"); project.mkdirs();
        final File external = new File(System.getProperty("user.home"), "external.png");
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(3, 5, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", external);
        final MainFrame[] frame = new MainFrame[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    WorkspaceTheme.install();
                    frame[0] = new MainFrame(new AppConfig("http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "", "Qwen3.8-27B", 10, .2, 8192, true, 200000, 800000));
                    JCheckBox thinking = (JCheckBox) field(frame[0], "codingThinkingBox");
                    thinking.doClick();
                    if (!((JCheckBox) field(frame[0], "databaseThinkingBox")).isSelected()) throw new AssertionError("Thinking state not synchronized");
                    Field root = MainFrame.class.getDeclaredField("projectRoot"); root.setAccessible(true); root.set(frame[0], project);
                    com.company.aicoding.session.ProjectStore store = (com.company.aicoding.session.ProjectStore) field(frame[0], "projectStore");
                    com.company.aicoding.session.ProjectRecord record = store.addOrUpdateProject(project);
                    Field currentProject = MainFrame.class.getDeclaredField("currentProject"); currentProject.setAccessible(true); currentProject.set(frame[0], record);
                    Field conversation = MainFrame.class.getDeclaredField("currentConversation"); conversation.setAccessible(true); conversation.set(frame[0], store.createConversation(record.getId(), "发送回归"));
                    call(frame[0], "setTreeRoot", new Class<?>[]{FileNode.class}, new ProjectScanner().scan(project));
                    ((JButton) field(frame[0], "generateButton")).setEnabled(true);
                    JTextArea area = (JTextArea) field(frame[0], "requirementArea");
                    if (!area.getTransferHandler().importData(new TransferHandler.TransferSupport(area, new StringSelection("保留文字")))) throw new AssertionError("text paste rejected");
                    if (!area.getText().contains("保留文字")) throw new AssertionError("text lost");
                    Transferable transfer = new Transferable() {
                        public DataFlavor[] getTransferDataFlavors() { return new DataFlavor[]{DataFlavor.javaFileListFlavor}; }
                        public boolean isDataFlavorSupported(DataFlavor flavor) { return DataFlavor.javaFileListFlavor.equals(flavor); }
                        public Object getTransferData(DataFlavor flavor) { return Arrays.asList(external); }
                    };
                    if (!area.getTransferHandler().importData(new TransferHandler.TransferSupport(area, transfer))) throw new AssertionError("file attachment rejected");
                } catch (Exception ex) { throw new RuntimeException(ex); }
            });
            boolean selected = false;
            for (int i = 0; i < 100 && !selected; i++) {
                Thread.sleep(100);
                final boolean[] ready = {false};
                SwingUtilities.invokeAndWait(() -> {
                    try { ready[0] = !((MessageAttachmentTray) field(frame[0], "codingAttachments")).isImporting() && ((MessageAttachmentTray) field(frame[0], "codingAttachments")).snapshot().size() == 1; }
                    catch (Exception ex) { throw new RuntimeException(ex); }
                });
                selected = ready[0];
            }
            if (!selected) throw new AssertionError("attachment was not added to composer");
            File imported = ((MessageAttachmentTray) field(frame[0], "codingAttachments")).snapshot().get(0);
            if (new File(project, "临时附件").exists()) throw new AssertionError("Attachment leaked into project");
            if (!external.isFile() || !Arrays.equals(Files.readAllBytes(external.toPath()), Files.readAllBytes(imported.toPath()))) throw new AssertionError("copy changed original bytes");
            File projectImage = new File(project, "project.png");
            Files.copy(external.toPath(), projectImage.toPath());
            File textFile = new File(project, "demo.java");
            Files.write(textFile.toPath(), "class Demo {}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            List<List<FileNode>> cases = Arrays.asList(Collections.<FileNode>emptyList(),
                    Arrays.asList(new FileNode(textFile, "demo.java", false)),
                    Arrays.asList(new FileNode(projectImage, "project.png", false)));
            int caseIndex = 0;
            for (List<FileNode> nodes : cases) {
                int before = requests.size();
                SwingUtilities.invokeAndWait(() -> {
                    try {
                        call(frame[0], "generateAuto", new Class<?>[]{String.class, List.class}, "你好", nodes);
                        if (!((MessageAttachmentTray) field(frame[0], "codingAttachments")).snapshot().isEmpty()) throw new AssertionError("Attachment was not cleared immediately on send");
                    }
                    catch (Exception ex) { throw new RuntimeException(ex); }
                });
                SwingWorker<?, ?> worker = (SwingWorker<?, ?>) field(frame[0], "currentWorker");
                worker.get(15, java.util.concurrent.TimeUnit.SECONDS);
                Thread.sleep(150);
                SwingUtilities.invokeAndWait(() -> {});
                if (requests.size() <= before) throw new AssertionError("No HTTP request for attachment case");
                String request = requests.get(before);
                if (!request.contains("\"enable_thinking\":true")) throw new AssertionError("Thinking checkbox not applied to request");
                if (request.contains("data:image/png;base64,") != (caseIndex == 0 || nodes.size() == 1 && nodes.get(0).getRelativePath().endsWith(".png"))) throw new AssertionError("Unexpected image payload");
                if (!((MessageAttachmentTray) field(frame[0], "codingAttachments")).snapshot().isEmpty()) throw new AssertionError("Successful send did not clear attachments");
                caseIndex++;
            }
            System.out.println("PASS: actual MainFrame send worker reaches model for no attachment, text-only attachment and image attachment");
            SwingUtilities.invokeAndWait(() -> {
                try { ((MessageAttachmentTray) field(frame[0], "databaseAttachments")).addFiles(Arrays.asList(external)); }
                catch (Exception ex) { throw new RuntimeException(ex); }
            });
            for (int i = 0; i < 100; i++) {
                Thread.sleep(40);
                final boolean[] pending = {true};
                SwingUtilities.invokeAndWait(() -> {
                    try { pending[0] = ((MessageAttachmentTray) field(frame[0], "databaseAttachments")).isImporting(); }
                    catch (Exception ex) { throw new RuntimeException(ex); }
                });
                if (!pending[0]) break;
            }
            for (int i = 0; i < 2; i++) {
                int before = requests.size();
                SwingUtilities.invokeAndWait(() -> {
                    try {
                        call(frame[0], "generateDatabase", new Class<?>[]{String.class}, "你好");
                        if (!((MessageAttachmentTray) field(frame[0], "databaseAttachments")).snapshot().isEmpty()) throw new AssertionError("Database attachment not cleared immediately");
                    }
                    catch (Exception ex) { throw new RuntimeException(ex); }
                });
                SwingWorker<?, ?> worker = (SwingWorker<?, ?>) field(frame[0], "currentWorker");
                worker.get(15, java.util.concurrent.TimeUnit.SECONDS);
                Thread.sleep(150);
                SwingUtilities.invokeAndWait(() -> {});
                if (requests.size() <= before || requests.get(before).contains("data:image/png;base64,") != (i == 0)) throw new AssertionError("Database attachment scope failed");
                if (!((MessageAttachmentTray) field(frame[0], "databaseAttachments")).snapshot().isEmpty()) throw new AssertionError("Database draft not cleared");
            }
            System.out.println("PASS: database mode image reaches model; next turn does not re-upload");
            SwingUtilities.invokeAndWait(() -> {
                try {
                    ((MessageAttachmentTray) field(frame[0], "codingAttachments")).addFiles(Arrays.asList(external, textFile));
                    ((MessageAttachmentTray) field(frame[0], "databaseAttachments")).addFiles(Arrays.asList(external, textFile));
                } catch (Exception ex) { throw new RuntimeException(ex); }
            });
            for (int i = 0; i < 100; i++) {
                Thread.sleep(40);
                final boolean[] pending = {true};
                SwingUtilities.invokeAndWait(() -> {
                    try { pending[0] = ((MessageAttachmentTray) field(frame[0], "codingAttachments")).isImporting()
                            || ((MessageAttachmentTray) field(frame[0], "databaseAttachments")).isImporting(); }
                    catch (Exception ex) { throw new RuntimeException(ex); }
                });
                if (!pending[0]) break;
            }
            SwingUtilities.invokeAndWait(() -> {
                try {
                    @SuppressWarnings("unchecked") List<ConversationMessage> messages = (List<ConversationMessage>) field(frame[0], "conversationMessages");
                    messages.clear();
                    messages.add(new ConversationMessage("user", "请根据这张图片，帮我分析界面布局。", 1));
                    messages.add(new ConversationMessage("assistant", "图片已作为视觉附件发送。\n\n可以结合图片内容继续提问，或让我生成代码。\n\n**说明**：执行过程可按需展开，附件不会自动发送。", 2));
                    messages.get(0).setSelectedPaths(Arrays.asList("src/deep/reference.java", "docs/reference.md"));
                    call(frame[0], "updateConversationArea", new Class<?>[0]);
                    JTextPane timeline = (JTextPane) field(frame[0], "conversationArea");
                    int initialFont=javax.swing.text.StyleConstants.getFontSize(timeline.getStyledDocument().getCharacterElement(0).getAttributes());
                    timeline.dispatchEvent(new java.awt.event.MouseWheelEvent(timeline,java.awt.event.MouseEvent.MOUSE_WHEEL,System.currentTimeMillis(),java.awt.event.InputEvent.CTRL_DOWN_MASK,20,20,0,false,java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL,3,-1));
                    if(((ConversationTextPane)timeline).zoom<=1)throw new AssertionError("Ctrl+wheel did not zoom conversation");
                    if(javax.swing.text.StyleConstants.getFontSize(timeline.getStyledDocument().getCharacterElement(0).getAttributes())<=initialFont)throw new AssertionError("Conversation font did not increase");
                    if(((ConversationTextPane)field(frame[0],"databaseConversationArea")).zoom!=1)throw new AssertionError("Local zoom changed the other mode");
                    ((ConversationTextPane)timeline).zoom=1;call(frame[0],"updateConversationArea",new Class<?>[0]);
                    if (timeline.getText().contains("src/deep/reference.java")) throw new AssertionError("Reference paths should be collapsed");
                    clickReferenceToggle(timeline);
                    if (!timeline.getText().contains("src/deep/reference.java")) throw new AssertionError("Reference paths did not expand");
                    clickReferenceToggle(timeline);
                    if (timeline.getText().contains("src/deep/reference.java")) throw new AssertionError("Reference paths did not collapse again");
                    ConversationMessage thoughtMessage=messages.get(1);
                    thoughtMessage.setThinkingRequested(true);thoughtMessage.setThinkingRunning(true);
                    thoughtMessage.setThinkingContent("这是独立思考，不属于正式回答。");
                    call(frame[0],"updateConversationArea",new Class<?>[0]);
                    if(!timeline.getText().contains("这是独立思考"))throw new AssertionError("Live reasoning not visible");
                    thoughtMessage.setThinkingRunning(false);
                    call(frame[0],"updateConversationArea",new Class<?>[0]);
                    if(timeline.getText().contains("这是独立思考"))throw new AssertionError("Finished reasoning not collapsed");
                    javax.swing.text.StyledDocument thoughtDoc=timeline.getStyledDocument();
                    for(int at=0;at<thoughtDoc.getLength();at++){
                        java.awt.Component component=javax.swing.text.StyleConstants.getComponent(thoughtDoc.getCharacterElement(at).getAttributes());
                        if(component instanceof JButton&&((JButton)component).getText().contains("思考过程")){((JButton)component).doClick();break;}
                    }
                    if(!timeline.getText().contains("这是独立思考"))throw new AssertionError("Cannot expand finished reasoning");
                    if(timeline.getText().indexOf("这是独立思考")>timeline.getText().indexOf("图片已作为"))throw new AssertionError("Reasoning not above answer");
                    JTextArea input = (JTextArea) field(frame[0], "requirementArea"); input.setText("");
                    ((JLabel) field(frame[0], "projectLabel")).setText("项目：界面回归示例");
                    FoldableCodePane code = (FoldableCodePane) field(frame[0], "originalArea");
                    code.setSyntaxPath("Demo.java");
                    code.setCodeText("public class Demo {\n    // 保留代码折叠、高亮与编辑能力\n    public String greet(String name) {\n        return \"你好，\" + name;\n    }\n}\n");
                    call(frame[0], "setTreeRoot", new Class<?>[]{FileNode.class}, new ProjectScanner().scan(project));
                    JPanel cards = (JPanel) field(frame[0], "cardPanel");
                    java.awt.CardLayout layout = (java.awt.CardLayout) field(frame[0], "cardLayout");
                    cards.setSize(com.formdev.flatlaf.util.UIScale.scale(args.length > 1 ? Integer.parseInt(args[1]) : 1280), com.formdev.flatlaf.util.UIScale.scale(850));
                    layout.show(cards, "workspace");
                    layoutTree(cards);
                    render(cards, new File(args[0] + "-coding.png"));
                    if (input.getHeight() < 40 || !((MessageAttachmentTray) field(frame[0], "codingAttachments")).isVisible()) throw new AssertionError("Composer clipped");
                    layout.show(cards, "database");
                    layoutTree(cards);
                    render(cards, new File(args[0] + "-database.png"));
                    SettingsDialog settings=new SettingsDialog(frame[0],(AppConfig)field(frame[0],"config"));
                    Method advanced=SettingsDialog.class.getDeclaredMethod("toggleAdvancedSettings");advanced.setAccessible(true);advanced.invoke(settings);
                    JPanel settingsPanel=(JPanel)settings.getContentPane();layoutTree(settingsPanel);
                    render(settingsPanel,new File(args[0]+"-settings.png"));settings.dispose();
                } catch (Exception ex) { throw new RuntimeException(ex); }
            });
            System.out.println("PASS: text paste, one-shot file transfer, source preserved, no project pollution, success clears pending, next message no upload, reference paths collapse/expand, both workspaces render");
            documentMode.set(true);
            SwingUtilities.invokeAndWait(()->{
                try{call(frame[0],"generateAuto",new Class<?>[]{String.class,List.class},"写一个6000字文档，文件名 report.md",Collections.<FileNode>emptyList());}
                catch(Exception ex){throw new RuntimeException(ex);}
            });
            boolean hasPartial=false;
            for(int attempt=0;attempt<100&&!hasPartial;attempt++){
                Thread.sleep(50);final boolean[] ready={false};
                SwingUtilities.invokeAndWait(()->{try{ready[0]=field(frame[0],"currentResponse")!=null;}catch(Exception ex){throw new RuntimeException(ex);}});hasPartial=ready[0];
            }
            if(!hasPartial)throw new AssertionError("No incremental preview before document completion");
            SwingUtilities.invokeAndWait(()->{try{call(frame[0],"generateChanges",new Class<?>[0]);}catch(Exception ex){throw new RuntimeException(ex);}});
            resumeGeneration.countDown();Thread.sleep(250);SwingUtilities.invokeAndWait(()->{});
            com.company.aicoding.model.AiChangeResponse partial=(com.company.aicoding.model.AiChangeResponse)field(frame[0],"currentResponse");
            if(partial==null||partial.getChanges().get(0).getNewContent().length()!=1500)throw new AssertionError("Cancelled document lost partial diff");
            File document=new File(project,"report.md");if(document.exists())throw new AssertionError("Draft auto-applied without approval");
            ((com.company.aicoding.apply.BackupService)field(frame[0],"backupService")).applyChange(partial.getChanges().get(0));
            SwingUtilities.invokeAndWait(()->{try{call(frame[0],"generateAuto",new Class<?>[]{String.class,List.class},"继续完成",Collections.<FileNode>emptyList());}catch(Exception ex){throw new RuntimeException(ex);}});
            SwingWorker<?,?> continued=(SwingWorker<?,?>)field(frame[0],"currentWorker");continued.get(15,java.util.concurrent.TimeUnit.SECONDS);
            Thread.sleep(150);SwingUtilities.invokeAndWait(()->{});
            com.company.aicoding.model.AiChangeResponse completed=(com.company.aicoding.model.AiChangeResponse)field(frame[0],"currentResponse");
            if(completed.getChanges().get(0).getNewContent().replaceAll("\\s","").length()!=6000)throw new AssertionError("Resume did not complete target");
            if(completed.getChanges().get(0).getEdits().isEmpty())throw new AssertionError("Applied partial was not continued via append edit");
            if(new String(Files.readAllBytes(document.toPath()),java.nio.charset.StandardCharsets.UTF_8).length()!=1500)throw new AssertionError("Resume auto-applied pending content");
            System.out.println("PASS: reasoning expands live and folds above answer; partial document diff survives cancel; applied partial resumes with append edits and no automatic writes");
        } finally {
            server.stop(0);
            SwingUtilities.invokeAndWait(() -> { if (frame[0] != null) frame[0].dispose(); });
        }
    }
    private static void clickReferenceToggle(JTextPane pane) {
        javax.swing.text.StyledDocument doc = pane.getStyledDocument();
        for (int i = 0; i < doc.getLength(); i++) {
            java.awt.Component component = javax.swing.text.StyleConstants.getComponent(doc.getCharacterElement(i).getAttributes());
            if (component instanceof JButton && ((JButton) component).getText().contains("参考文件")) {
                ((JButton) component).doClick(); return;
            }
        }
        throw new AssertionError("Missing reference toggle");
    }
}
