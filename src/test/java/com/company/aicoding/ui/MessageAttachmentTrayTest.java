package com.company.aicoding.ui;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import javax.swing.*;
import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import static org.junit.Assert.*;

public class MessageAttachmentTrayTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private MessageAttachmentTray tray;
    private JTextArea area;
    private void create() throws Exception {
        final File root = temporary.newFolder("cache");
        SwingUtilities.invokeAndWait(() -> {
            tray = new MessageAttachmentTray(root);
            area = new JTextArea();
            TextEditingActions.install(area);
            area.setTransferHandler(tray.handler(area.getTransferHandler()));
        });
    }
    private void awaitImport() throws Exception {
        for (int i = 0; i < 100; i++) {
            final boolean[] importing = {true};
            SwingUtilities.invokeAndWait(() -> importing[0] = tray.isImporting());
            if (!importing[0]) return;
            Thread.sleep(30);
        }
        fail("Attachment import did not finish");
    }
    private Transferable transfer(final DataFlavor flavor, final Object value) {
        return new Transferable() {
            public DataFlavor[] getTransferDataFlavors() { return new DataFlavor[]{flavor}; }
            public boolean isDataFlavorSupported(DataFlavor candidate) { return flavor.equals(candidate); }
            public Object getTransferData(DataFlavor candidate) throws UnsupportedFlavorException {
                if (!isDataFlavorSupported(candidate)) throw new UnsupportedFlavorException(candidate);
                return value;
            }
        };
    }
    @Test public void textPasteStillUsesNormalEditing() throws Exception {
        create();
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(area.getTransferHandler().importData(area, new StringSelection("文字粘贴")));
            assertEquals("文字粘贴", area.getText());
            assertTrue(tray.snapshot().isEmpty());
        });
    }
    @Test public void officeTextWinsOverItsBitmapRepresentation()throws Exception{
        create();final String content="姓名\t工号\n张三\t001\n";
        Transferable office=new Transferable(){
            public DataFlavor[] getTransferDataFlavors(){return new DataFlavor[]{DataFlavor.imageFlavor,DataFlavor.stringFlavor};}
            public boolean isDataFlavorSupported(DataFlavor f){return f.equals(DataFlavor.imageFlavor)||f.equals(DataFlavor.stringFlavor);}
            public Object getTransferData(DataFlavor f)throws UnsupportedFlavorException{
                if(f.equals(DataFlavor.stringFlavor))return content;
                if(f.equals(DataFlavor.imageFlavor))throw new AssertionError("Office bitmap should not be read");
                throw new UnsupportedFlavorException(f);
            }
        };
        SwingUtilities.invokeAndWait(()->{
            assertTrue(area.getTransferHandler().canImport(area,office.getTransferDataFlavors()));
            assertTrue(area.getTransferHandler().importData(area,office));assertEquals(content,area.getText());assertTrue(tray.snapshot().isEmpty());
        });
    }
    @Test public void fileCopiesAreIsolatedAndSuccessConsumesOnlyItsSnapshot() throws Exception {
        create();
        File source = temporary.newFile("original.txt");
        Files.write(source.toPath(), "reference".getBytes("UTF-8"));
        SwingUtilities.invokeAndWait(() -> {
            tray.setScope("conversation-a");
            assertTrue(area.getTransferHandler().importData(area, transfer(DataFlavor.javaFileListFlavor, Arrays.asList(source))));
            tray.setScope("conversation-b");
        });
        awaitImport();
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(tray.snapshot().isEmpty());
            tray.setScope("conversation-a");
            assertEquals(1, tray.snapshot().size());
            assertNotEquals(source, tray.snapshot().get(0));
            java.util.List<File> snapshot = tray.snapshot();
            tray.setBusy(true);
            assertFalse(area.getTransferHandler().canImport(area, new DataFlavor[]{DataFlavor.imageFlavor}));
            tray.setBusy(false); // Failed/cancelled tasks retain the draft.
            assertEquals(snapshot, tray.snapshot());
            tray.consume(snapshot);
            assertTrue(tray.snapshot().isEmpty());
            assertTrue(snapshot.get(0).isFile()); // History storage survives consumption.
        });
        assertEquals("reference", new String(Files.readAllBytes(source.toPath()), "UTF-8"));
    }
    @Test public void clipboardScreenshotRetainsRealDimensionsAndSupportsReadOnlyContext() throws Exception {
        create();
        BufferedImage image = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
        SwingUtilities.invokeAndWait(() -> assertTrue(area.getTransferHandler().importData(area, transfer(DataFlavor.imageFlavor, image))));
        awaitImport();
        final java.util.List<File> files = new ArrayList<File>();
        SwingUtilities.invokeAndWait(() -> files.addAll(tray.snapshot()));
        assertEquals(1, files.size());
        BufferedImage saved = javax.imageio.ImageIO.read(files.get(0));
        assertEquals(120, saved.getWidth()); assertEquals(80, saved.getHeight());
        assertTrue(MessageAttachmentTray.read(files, 200000, 800000).get(0).isReadOnlyContext());
        assertEquals(1, MessageAttachmentTray.names(files).size());
    }
    @Test public void missingFileFailsInsteadOfSilentlyOmittingAttachment() throws Exception {
        try { MessageAttachmentTray.read(Arrays.asList(new File(temporary.getRoot(), "missing.txt")), 200000, 800000); fail("missing file accepted"); }
        catch (java.io.IOException expected) { assertTrue(expected.getMessage().contains("重新添加")); }
    }
    @Test public void sendClearsImmediatelyAndFailureRestoresOnlyOriginatingConversation() throws Exception {
        create();
        BufferedImage image = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
        SwingUtilities.invokeAndWait(() -> {
            tray.setScope("origin");
            area.getTransferHandler().importData(area, transfer(DataFlavor.imageFlavor, image));
        });
        awaitImport();
        SwingUtilities.invokeAndWait(() -> {
            String scope = tray.getScope();
            java.util.List<File> sent = tray.takeForSend();
            assertEquals(1, sent.size());
            assertTrue(tray.snapshot().isEmpty());
            assertFalse(tray.isVisible());
            assertTrue(sent.get(0).isFile());
            tray.setScope("other");
            tray.restore(scope, sent);
            assertTrue(tray.snapshot().isEmpty());
            tray.setScope("origin");
            assertEquals(sent, tray.snapshot());
            tray.restore(scope, sent);
            assertEquals(1, tray.snapshot().size());
        });
    }
}
