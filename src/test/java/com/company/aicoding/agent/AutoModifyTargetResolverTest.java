package com.company.aicoding.agent;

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

public class AutoModifyTargetResolverTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void collectsFilesFromPathBearingActions() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File src = new File(root, "src");
        assertTrue(src.mkdir());
        Files.write(new File(src, "App.java").toPath(),
                "class App {}".getBytes(StandardCharsets.UTF_8));

        AgentAction action = new AgentAction();
        action.setAction("readSymbol");
        action.setPaths(Arrays.asList("src/App.java"));

        List<String> paths = new AutoModifyTargetResolver()
                .collectObservedFiles(root, action, "=== SYMBOL src/App.java lines 1-1 ===\n1: class App {}\n");

        assertEquals(Arrays.asList("src/App.java"), paths);
    }

    @Test
    public void collectsFilesFromSearchAndFindResults() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File src = new File(root, "src");
        assertTrue(src.mkdir());
        Files.write(new File(src, "LoginService.java").toPath(),
                "class LoginService {}".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(root, "README.md").toPath(),
                "readme".getBytes(StandardCharsets.UTF_8));

        AgentAction action = new AgentAction();
        action.setAction("searchText");

        List<String> paths = new AutoModifyTargetResolver().collectObservedFiles(root, action,
                "src/LoginService.java score=4\n"
                        + "  line 1: class LoginService {}\n"
                        + "README.md\n"
                        + "missing.java\n");

        assertEquals(Arrays.asList("src/LoginService.java", "README.md"), paths);
    }
}
