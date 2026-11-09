package com.company.aicoding.apply;

import com.company.aicoding.model.AiFileChange;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BackupServiceTest {
    @Test public void savesNewPreviewIntoEmptyFileAndAllowsRepeatedSave() throws Exception {
        File target = temporaryFolder.newFile("partial.md");
        AiFileChange change = new AiFileChange();
        change.setTargetFile(target); change.setPath("partial.md");
        change.setNewFile(true); change.setNewContent("已生成的部分正文");
        BackupService service = backupService();
        assertTrue(service.applyChange(change).isFile());
        assertEquals("已生成的部分正文", read(target));
        assertEquals(null, service.applyChange(change));
    }

    @Test(expected = java.io.IOException.class) public void neverOverwritesDivergentNewFile() throws Exception {
        File target = temporaryFolder.newFile("conflict.md");
        Files.write(target.toPath(), "用户已有内容".getBytes(StandardCharsets.UTF_8));
        AiFileChange change = new AiFileChange();
        change.setTargetFile(target); change.setPath("conflict.md");
        change.setNewFile(true); change.setNewContent("部分正文");
        try { backupService().applyChange(change); }
        finally { assertEquals("用户已有内容", read(target)); }
    }
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void backsUpAppliesAndRestoresLatestBackup() throws Exception {
        File target = temporaryFolder.newFile("Demo.java");
        Files.write(target.toPath(), "class Demo {}".getBytes(StandardCharsets.UTF_8));

        AiFileChange change = new AiFileChange();
        change.setPath("Demo.java");
        change.setTargetFile(target);
        change.setNewContent("class Demo { int x; }");

        BackupService backupService = backupService();
        File backup = backupService.applyChange(change);

        assertTrue(backup.isFile());
        assertTrue(!target.getParentFile().getCanonicalFile().equals(backup.getParentFile().getCanonicalFile()));
        assertEquals("class Demo { int x; }", read(target));

        backupService.restoreLatestBackup(change);
        assertEquals("class Demo {}", read(target));
    }

    @Test
    public void createsNewFileWithoutBackup() throws Exception {
        File project = temporaryFolder.newFolder("new-file-project");
        File target = new File(project, "src/NewPage.html");

        AiFileChange change = new AiFileChange();
        change.setPath("src/NewPage.html");
        change.setTargetFile(target);
        change.setNewFile(true);
        change.setNewContent("<html></html>");

        File backup = backupService().applyChange(change);

        assertEquals(null, backup);
        assertTrue(target.isFile());
        assertEquals("<html></html>", read(target));
    }

    @Test(expected = java.io.IOException.class)
    public void rejectsFileChangedAfterPreview() throws Exception {
        File target = temporaryFolder.newFile("Changed.java");
        Files.write(target.toPath(), "original".getBytes(StandardCharsets.UTF_8));

        AiFileChange change = new AiFileChange();
        change.setPath("Changed.java");
        change.setTargetFile(target);
        change.setOriginalContent("original");
        change.setCharsetName("UTF-8");
        change.setNewContent("generated");

        Files.write(target.toPath(), "edited-in-idea".getBytes(StandardCharsets.UTF_8));
        backupService().applyChange(change);
    }

    private String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void writesUsingOriginalGbkEncoding() throws Exception {
        File target = temporaryFolder.newFile("GbkDemo.java");
        Files.write(target.toPath(), "class Demo { String text = \"鍘熸枃\"; }".getBytes(Charset.forName("GBK")));

        AiFileChange change = new AiFileChange();
        change.setPath("GbkDemo.java");
        change.setTargetFile(target);
        change.setCharsetName("GBK");
        change.setNewContent("class Demo { String text = \"淇敼\"; }");

        backupService().applyChange(change);

        byte[] bytes = Files.readAllBytes(target.toPath());
        assertEquals("class Demo { String text = \"淇敼\"; }", new String(bytes, Charset.forName("GBK")));
        assertFalseContainsUtf8Replacement(bytes);
    }

    @Test
    public void preservesUtf8BomWhenWriting() throws Exception {
        File target = temporaryFolder.newFile("BomDemo.java");
        Files.write(target.toPath(), new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'a'});

        AiFileChange change = new AiFileChange();
        change.setPath("BomDemo.java");
        change.setTargetFile(target);
        change.setCharsetName("UTF-8");
        change.setUtf8Bom(true);
        change.setNewContent("class Demo {}");

        backupService().applyChange(change);

        byte[] bytes = Files.readAllBytes(target.toPath());
        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
        assertEquals("class Demo {}", new String(Arrays.copyOfRange(bytes, 3, bytes.length), StandardCharsets.UTF_8));
    }

    @Test
    public void findsAndRestoresBackupEntriesInProject() throws Exception {
        File project = temporaryFolder.newFolder("project");
        File sourceDir = new File(project, "src");
        assertTrue(sourceDir.mkdirs());
        File target = new File(sourceDir, "Demo.java");
        Files.write(target.toPath(), "new content".getBytes(StandardCharsets.UTF_8));
        File backup = new File(sourceDir, "Demo.java.ai.20260624_091500.bak");
        Files.write(backup.toPath(), "old content".getBytes(StandardCharsets.UTF_8));

        BackupService backupService = backupService();
        List<BackupEntry> backups = backupService.findBackups(project);

        assertEquals(1, backups.size());
        assertEquals("src/Demo.java", backups.get(0).getRelativePath());

        backupService.restoreBackup(backups.get(0));

        assertEquals("old content", new String(Files.readAllBytes(target.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void backupScanSkipsGeneratedBuildDirectories() throws Exception {
        File project = temporaryFolder.newFolder("large-project");
        File sourceDir = new File(project, "src");
        File targetDir = new File(project, "target/generated");
        assertTrue(sourceDir.mkdirs());
        assertTrue(targetDir.mkdirs());
        Files.write(new File(sourceDir, "Demo.java.ai.20260624_091500.bak").toPath(),
                "source backup".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(targetDir, "Noise.java.ai.20260624_091500.bak").toPath(),
                "generated backup".getBytes(StandardCharsets.UTF_8));

        List<BackupEntry> backups = backupService().findBackups(project);

        assertEquals(1, backups.size());
        assertEquals("src/Demo.java", backups.get(0).getRelativePath());
    }

    @Test
    public void createsUniqueBackupsWhenCalledRapidly() throws Exception {
        File project = temporaryFolder.newFolder("rapid-project");
        File target = new File(project, "Demo.java");
        Files.write(target.toPath(), "first".getBytes(StandardCharsets.UTF_8));

        BackupService backupService = backupService();
        File firstBackup = backupService.createBackup(target);
        File secondBackup = backupService.createBackup(target);

        assertTrue(firstBackup.isFile());
        assertTrue(secondBackup.isFile());
        assertTrue(!firstBackup.getName().equals(secondBackup.getName()));
        assertEquals(2, backupService.findBackups(project).size());
    }

    @Test
    public void deletesOnlyCentralBackupsForSelectedProject() throws Exception {
        File backupRoot = temporaryFolder.newFolder("central-backups");
        BackupService backupService = new BackupService(backupRoot);
        File projectA = temporaryFolder.newFolder("project-a");
        File projectB = temporaryFolder.newFolder("project-b");
        File targetA = new File(projectA, "Demo.java");
        File targetB = new File(projectB, "Demo.java");
        Files.write(targetA.toPath(), "a".getBytes(StandardCharsets.UTF_8));
        Files.write(targetB.toPath(), "b".getBytes(StandardCharsets.UTF_8));

        backupService.createBackup(targetA);
        backupService.createBackup(targetB);

        assertEquals(1, backupService.findBackups(projectA).size());
        assertEquals(1, backupService.findBackups(projectB).size());

        int deleted = backupService.deleteCentralBackups(projectA);

        assertEquals(1, deleted);
        assertEquals(0, backupService.findBackups(projectA).size());
        assertEquals(1, backupService.findBackups(projectB).size());
        assertEquals("a", read(targetA));
        assertEquals("b", read(targetB));
    }

    @Test
    public void latestBackupUsesBackupNameTimeInsteadOfCopiedFileAttributes() throws Exception {
        File project = temporaryFolder.newFolder("timestamp-project");
        File target = new File(project, "Demo.java");
        Files.write(target.toPath(), "current".getBytes(StandardCharsets.UTF_8));

        File olderByName = new File(project, "Demo.java.ai.20260624_091500.bak");
        File newerByName = new File(project, "Demo.java.ai.20260624_101500.bak");
        Files.write(olderByName.toPath(), "older".getBytes(StandardCharsets.UTF_8));
        Files.write(newerByName.toPath(), "newer".getBytes(StandardCharsets.UTF_8));
        olderByName.setLastModified(System.currentTimeMillis());
        newerByName.setLastModified(1000L);

        AiFileChange change = new AiFileChange();
        change.setPath("Demo.java");
        change.setTargetFile(target);

        backupService().restoreLatestBackup(change);

        assertEquals("newer", read(target));
    }

    private void assertFalseContainsUtf8Replacement(byte[] bytes) {
        for (int i = 0; i < bytes.length - 2; i++) {
            assertTrue(bytes[i] != (byte) 0xEF || bytes[i + 1] != (byte) 0xBF || bytes[i + 2] != (byte) 0xBD);
        }
    }

    private BackupService backupService() throws Exception {
        return new BackupService(temporaryFolder.newFolder("backups-" + System.nanoTime()));
    }
}
