package com.company.aicoding.project;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ProjectScannerTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void scansCodeFilesAndIgnoresBuildArtifacts() throws Exception {
        File root = temporaryFolder.newFolder("demo");
        File src = new File(root, "src/main/java/example");
        assertTrue(src.mkdirs());
        Files.write(new File(src, "UserService.java").toPath(), "class UserService {}".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(src, "script.py").toPath(), "print('ok')".getBytes(StandardCharsets.UTF_8));

        File target = new File(root, "target/classes");
        assertTrue(target.mkdirs());
        Files.write(new File(target, "UserService.class").toPath(), new byte[]{1, 2, 3});

        File svn = new File(root, ".svn");
        assertTrue(svn.mkdirs());
        Files.write(new File(svn, "entries").toPath(), "metadata".getBytes(StandardCharsets.UTF_8));

        File idea = new File(root, ".idea");
        assertTrue(idea.mkdirs());
        Files.write(new File(idea, "workspace.xml").toPath(), "<xml/>".getBytes(StandardCharsets.UTF_8));

        File nodeModules = new File(root, "node_modules/pkg");
        assertTrue(nodeModules.mkdirs());
        Files.write(new File(nodeModules, "index.js").toPath(), "module.exports = {}".getBytes(StandardCharsets.UTF_8));

        File dist = new File(root, "dist");
        assertTrue(dist.mkdirs());
        Files.write(new File(dist, "bundle.js").toPath(), "var bundle = true;".getBytes(StandardCharsets.UTF_8));

        File logs = new File(root, "logs");
        assertTrue(logs.mkdirs());
        Files.write(new File(logs, "app.log").toPath(), "log".getBytes(StandardCharsets.UTF_8));

        Files.write(new File(root, "lib.jar").toPath(), new byte[]{1, 2, 3});
        Files.write(new File(root, "archive.rar").toPath(), new byte[]{1, 2, 3});
        Files.write(new File(root, "readme.docx").toPath(), new byte[]{1, 2, 3});
        Files.write(new File(root, "screen.png").toPath(), new byte[]{1, 2, 3});

        FileNode scanned = new ProjectScanner().scan(root);
        String tree = flatten(scanned);

        assertTrue(tree.contains("src/main/java/example/UserService.java"));
        assertTrue(tree.contains("src/main/java/example/script.py"));
        assertTrue(tree.contains("readme.docx"));
        assertTrue(tree.contains("screen.png"));
        assertFalse(tree.contains("target"));
        assertFalse(tree.contains(".svn"));
        assertFalse(tree.contains(".idea"));
        assertFalse(tree.contains("node_modules"));
        assertFalse(tree.contains("dist"));
        assertFalse(tree.contains("logs"));
        assertFalse(tree.contains(".class"));
        assertTrue(tree.contains("lib.jar"));
        assertTrue(tree.contains("archive.rar"));
    }

    @Test
    public void keepsTemporaryAttachmentFolderAtTop() throws Exception {
        File root = temporaryFolder.newFolder("attachment-order");
        File src = new File(root, "src");
        File temp = new File(root, "临时附件");
        assertTrue(src.mkdirs());
        assertTrue(temp.mkdirs());
        Files.write(new File(src, "Demo.java").toPath(), "class Demo {}".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(temp, "note.pdf").toPath(), "%PDF".getBytes(StandardCharsets.UTF_8));

        FileNode scanned = new ProjectScanner().scan(root);

        assertTrue(scanned.getChildren().size() >= 2);
        assertEquals("临时附件", scanned.getChildren().get(0).getFile().getName());
    }

    private String flatten(FileNode node) {
        StringBuilder builder = new StringBuilder();
        flatten(node, builder);
        return builder.toString();
    }

    private void flatten(FileNode node, StringBuilder builder) {
        builder.append(node.getRelativePath()).append('\n');
        for (FileNode child : node.getChildren()) {
            flatten(child, builder);
        }
    }
}
