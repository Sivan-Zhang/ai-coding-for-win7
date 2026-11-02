package com.company.aicoding.project;

import org.junit.Test;

import java.io.File;
import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class ProjectPathsTest {
    @Test
    public void stripsProjectRootNameFromModelPath() {
        File root = new File("C:/work/test");

        assertEquals("2048.html", ProjectPaths.normalizeRelativePath(root, "test/2048.html"));
        assertEquals("src/App.java", ProjectPaths.normalizeRelativePath(root, "./src\\App.java"));
    }

    @Test
    public void rejectsUnsafeModelFilePaths() throws Exception {
        File root = new File("C:/work/test");

        assertEquals("src/App.java", ProjectPaths.normalizeSafeRelativeFilePath(root, "./src\\App.java"));
        assertUnsafe(root, "C:/Windows/system.ini");
        assertUnsafe(root, "../outside.txt");
        assertUnsafe(root, "src/App?.java");
        assertUnsafe(root, "src/App.java\nnext");
        assertUnsafe(root, "src/\tnew.txt");assertUnsafe(root,"src/CON.txt");assertUnsafe(root,"src/foo./a.txt");
        assertEquals("src/App.java",ProjectPaths.normalizeSafeRelativeFilePath(root,"`src\\App.java`"));
    }

    private void assertUnsafe(File root, String path) throws Exception {
        try {
            ProjectPaths.normalizeSafeRelativeFilePath(root, path);
            fail("Expected invalid path: " + path);
        } catch (IOException expected) {
            // Expected.
        }
    }
}
