package com.company.aicoding.search;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ProjectSearchServiceTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void searchesFileNamesAndContentWhileIgnoringBuildFolders() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File src = new File(root, "src");
        assertTrue(src.mkdir());
        Files.write(new File(src, "LoginController.java").toPath(),
                "class LoginController { void login() {} }".getBytes(StandardCharsets.UTF_8));
        File target = new File(root, "target");
        assertTrue(target.mkdir());
        Files.write(new File(target, "LoginService.java").toPath(),
                "class LoginService {}".getBytes(StandardCharsets.UTF_8));

        List<SearchResult> results = new ProjectSearchService().search(root,
                Arrays.asList("login"), 10);

        assertEquals(1, results.size());
        assertEquals("src/LoginController.java", results.get(0).getRelativePath());
    }
}
