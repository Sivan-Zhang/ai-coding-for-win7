package com.company.aicoding.apply;

import com.company.aicoding.model.AiFileChange;
import com.company.aicoding.model.AiFileEdit;
import com.company.aicoding.model.SelectedFile;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class ChangeValidatorTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void bindsOnlySelectedFiles() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File source = new File(root, "src/Demo.java");
        assertNotNull(source.getParentFile());
        assertEquals(true, source.getParentFile().mkdirs());
        Files.write(source.toPath(), "class Demo {}".getBytes(StandardCharsets.UTF_8));

        SelectedFile selectedFile = new SelectedFile(source, "src/Demo.java", "class Demo {}");
        AiFileChange change = new AiFileChange();
        change.setPath("src\\Demo.java");
        change.setNewContent("class Demo { int x; }");

        new ChangeValidator(root).bindAndValidate(Arrays.asList(change), Arrays.asList(selectedFile));

        assertEquals("src/Demo.java", change.getPath());
        assertEquals(source.getCanonicalFile(), change.getTargetFile());
        assertEquals("class Demo {}", change.getOriginalContent());
    }

    @Test
    public void resolvesUniqueLocalEditsIntoNewContent() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File source = new File(root, "Demo.java");
        Files.write(source.toPath(), "class Demo {\n    int value;\n}\n".getBytes(StandardCharsets.UTF_8));

        SelectedFile selectedFile = new SelectedFile(source, "Demo.java", "class Demo {\n    int value;\n}\n");
        AiFileEdit edit = new AiFileEdit();
        edit.setOldText("    int value;");
        edit.setNewText("    int value = 1;");
        AiFileChange change = new AiFileChange();
        change.setPath("Demo.java");
        change.setEdits(Arrays.asList(edit));

        new ChangeValidator(root).bindAndValidate(Arrays.asList(change), Arrays.asList(selectedFile));

        assertEquals("class Demo {\n    int value = 1;\n}\n", change.getNewContent());
    }

    @Test(expected = IOException.class)
    public void rejectsAmbiguousLocalEdits() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File source = new File(root, "Demo.java");
        Files.write(source.toPath(), "value\nvalue\n".getBytes(StandardCharsets.UTF_8));
        SelectedFile selectedFile = new SelectedFile(source, "Demo.java", "value\nvalue\n");
        AiFileEdit edit = new AiFileEdit();
        edit.setOldText("value");
        edit.setNewText("changed");
        AiFileChange change = new AiFileChange();
        change.setPath("Demo.java");
        change.setEdits(Arrays.asList(edit));

        new ChangeValidator(root).bindAndValidate(Arrays.asList(change), Arrays.asList(selectedFile));
    }

    @Test(expected = IOException.class)
    public void rejectsUnselectedReturnedPath() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File source = new File(root, "src/Demo.java");
        assertEquals(true, source.getParentFile().mkdirs());
        Files.write(source.toPath(), "class Demo {}".getBytes(StandardCharsets.UTF_8));

        SelectedFile selectedFile = new SelectedFile(source, "src/Demo.java", "class Demo {}");
        AiFileChange change = new AiFileChange();
        change.setPath("src/Other.java");
        change.setNewContent("class Other {}");

        new ChangeValidator(root).bindAndValidate(Arrays.asList(change), Arrays.asList(selectedFile));
    }

    @Test
    public void bindsNewFileWhenItWasProvidedAsWritableTarget() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File target = new File(root, "pages/Game.html");

        SelectedFile selectedFile = new SelectedFile(target, "pages/Game.html", "");
        AiFileChange change = new AiFileChange();
        change.setPath("pages/Game.html");
        change.setNewContent("<html></html>");

        new ChangeValidator(root).bindAndValidate(Arrays.asList(change), Arrays.asList(selectedFile));

        assertEquals("pages/Game.html", change.getPath());
        assertEquals(target.getCanonicalFile(), change.getTargetFile());
        assertEquals("", change.getOriginalContent());
        assertEquals(true, change.isNewFile());
    }

    @Test
    public void bindsNewFileWhenModelIncludesProjectRootName() throws Exception {
        File root = temporaryFolder.newFolder("test");
        File target = new File(root, "pages/Game.html");

        SelectedFile selectedFile = new SelectedFile(target, "pages/Game.html", "", "UTF-8", false, true);
        AiFileChange change = new AiFileChange();
        change.setPath("test/pages/Game.html");
        change.setNewContent("<html></html>");

        new ChangeValidator(root).bindAndValidate(Arrays.asList(change), Arrays.asList(selectedFile));

        assertEquals("pages/Game.html", change.getPath());
        assertEquals(target.getCanonicalFile(), change.getTargetFile());
        assertEquals(true, change.isNewFile());
    }

    @Test(expected = IOException.class)
    public void rejectsDuplicateReturnedPath() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File source = new File(root, "src/Demo.java");
        assertEquals(true, source.getParentFile().mkdirs());
        Files.write(source.toPath(), "class Demo {}".getBytes(StandardCharsets.UTF_8));

        SelectedFile selectedFile = new SelectedFile(source, "src/Demo.java", "class Demo {}");
        AiFileChange first = new AiFileChange();
        first.setPath("src/Demo.java");
        first.setNewContent("class Demo { int x; }");
        AiFileChange second = new AiFileChange();
        second.setPath("project/src/Demo.java");
        second.setNewContent("class Demo { int y; }");

        new ChangeValidator(root).bindAndValidate(Arrays.asList(first, second), Arrays.asList(selectedFile));
    }

    @Test(expected = IOException.class)
    public void rejectsChangesToReadOnlyContextFiles() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File image = new File(root, "screen.png");
        Files.write(image.toPath(), new byte[]{1, 2, 3});

        SelectedFile selectedFile = new SelectedFile(image, "screen.png", "[image]", "UTF-8", false, false, true);
        AiFileChange change = new AiFileChange();
        change.setPath("screen.png");
        change.setNewContent("not an image");

        new ChangeValidator(root).bindAndValidate(Arrays.asList(change), Arrays.asList(selectedFile));
    }

    @Test(expected = IOException.class)
    public void rejectsEmptyChanges() throws Exception {
        File root = temporaryFolder.newFolder("project");

        new ChangeValidator(root).bindAndValidate(Arrays.<AiFileChange>asList(), Arrays.<SelectedFile>asList());
    }
}
