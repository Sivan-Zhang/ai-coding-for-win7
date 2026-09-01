package com.company.aicoding.ui;

import com.company.aicoding.apply.BackupEntry;
import com.company.aicoding.apply.BackupService;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertTrue;

public class BackupManagerDialogTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void opensWithoutWaitingForBackupScan() throws Exception {
        Assume.assumeFalse(GraphicsEnvironment.isHeadless());
        final CountDownLatch scanStarted = new CountDownLatch(1);
        final CountDownLatch finishScan = new CountDownLatch(1);
        final File project = temporaryFolder.newFolder("project");
        BackupService slowService = new BackupService(temporaryFolder.newFolder("backups")) {
            @Override
            public List<BackupEntry> findBackups(File projectRoot) throws IOException {
                scanStarted.countDown();
                try {
                    if (!finishScan.await(5, TimeUnit.SECONDS)) {
                        throw new IOException("测试备份扫描等待超时");
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IOException("测试备份扫描被中断", ex);
                }
                return Collections.emptyList();
            }
        };
        final AtomicReference<BackupManagerDialog> dialog = new AtomicReference<BackupManagerDialog>();
        long startedAt = System.currentTimeMillis();
        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                dialog.set(new BackupManagerDialog(null, slowService, project));
            }
        });
        long elapsed = System.currentTimeMillis() - startedAt;

        assertTrue("备份管理窗口构建不应等待扫描完成", elapsed < 1000L);
        assertTrue("备份扫描应已在后台启动", scanStarted.await(2, TimeUnit.SECONDS));
        finishScan.countDown();
        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                dialog.get().dispose();
            }
        });
    }
}
