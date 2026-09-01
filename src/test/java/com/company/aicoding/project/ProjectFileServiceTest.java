package com.company.aicoding.project;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ProjectFileServiceTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void createsFolderAndFileInsideProject() throws Exception {
        File root = temporaryFolder.newFolder("project");
        ProjectFileService service = new ProjectFileService();

        File folder = service.createFolder(root, root, "scripts");
        File file = service.createFile(root, folder, "demo.py");

        assertTrue(folder.isDirectory());
        assertTrue(file.isFile());
        assertEquals("scripts/demo.py", root.toURI().relativize(file.toURI()).getPath());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNestedFileNameInput() throws Exception {
        File root = temporaryFolder.newFolder("project");

        new ProjectFileService().createFile(root, root, "../outside.txt");
    }

    @Test
    public void readsAndSavesEditableFileWithOriginalGbkEncoding() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File file = new File(root, "note.txt");
        Files.write(file.toPath(), "原文".getBytes(Charset.forName("GBK")));

        ProjectFileService service = new ProjectFileService();
        EditableFile editableFile = service.readEditableFile(root, file, 10000L);
        service.saveEditableFile(root, editableFile, "修改");

        assertEquals("修改", new String(Files.readAllBytes(file.toPath()), Charset.forName("GBK")));
    }

    @Test
    public void preservesUtf8BomWhenSavingEditableFile() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File file = new File(root, "bom.txt");
        Files.write(file.toPath(), new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'a'});

        ProjectFileService service = new ProjectFileService();
        EditableFile editableFile = service.readEditableFile(root, file, 10000L);
        service.saveEditableFile(root, editableFile, "b");

        byte[] bytes = Files.readAllBytes(file.toPath());
        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
        assertEquals("b", new String(new byte[]{bytes[3]}, StandardCharsets.UTF_8));
    }

    @Test
    public void copiesMovesRenamesAndDeletesInsideProject() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File sourceDir = new File(root, "source");
        File targetDir = new File(root, "target");
        assertTrue(sourceDir.mkdir());
        assertTrue(targetDir.mkdir());
        File file = new File(sourceDir, "note.txt");
        Files.write(file.toPath(), "hello".getBytes(StandardCharsets.UTF_8));

        ProjectFileService service = new ProjectFileService();
        File copied = service.copyToDirectory(root, file, targetDir);
        service.delete(root, copied);
        File moved = service.moveToDirectory(root, file, targetDir);
        File renamed = service.rename(root, moved, "renamed.txt");

        assertTrue(renamed.isFile());
        assertTrue(!file.exists());
        assertTrue(!copied.exists());
        assertEquals("hello", new String(Files.readAllBytes(renamed.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void copyCreatesUniqueNameWhenTargetExists() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File file = new File(root, "note.txt");
        Files.write(file.toPath(), "hello".getBytes(StandardCharsets.UTF_8));

        File copied = new ProjectFileService().copyToDirectory(root, file, root);

        assertTrue(copied.isFile());
        assertEquals("note - copy.txt", copied.getName());
    }

    @Test(expected = java.io.IOException.class)
    public void rejectsMovingFolderIntoItsOwnChild() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File parent = new File(root, "parent");
        File child = new File(parent, "child");
        assertTrue(child.mkdirs());

        new ProjectFileService().moveToDirectory(root, parent, child);
    }
}
