package com.company.aicoding.ui;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import static org.junit.Assert.*;

public class WebCaptureDialogTest {
    @Rule public TemporaryFolder directory = new TemporaryFolder();

    @Test public void capturedTableBecomesAnOrdinaryReadOnlyMessageAttachment() throws Exception {
        String captured = "COMPLETE\n生产日报\n产线\t产量\nA\t240";
        String preview = BrowserDocumentCapture.previewText(captured);
        assertTrue(preview.startsWith("生产日报\n\n"));
        assertTrue(preview.endsWith("产线\t产量\nA\t240"));
        File storage = directory.newFolder();
        MessageAttachmentTray tray = new MessageAttachmentTray(storage);
        assertTrue(tray.addWebText(preview));
        assertTrue(MessageAttachmentTray.read(tray.snapshot(), 200000, 800000).get(0)
                .getContent().contains("A\t240"));
    }

    @Test public void partialBrowserDocumentIsMarkedInPreview() throws Exception {
        assertTrue(BrowserDocumentCapture.previewText("PARTIAL\n报告\n正文").endsWith("[网页较长，本次提取了前部内容。]"));
    }
}
