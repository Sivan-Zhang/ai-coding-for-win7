package com.company.aicoding.agent;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ProjectAgentToolsTest {
    @Test
    public void findsNestedBasenamesAndExactIgnoredDirectoryPaths() throws Exception {
        File root = temporaryFolder.newFolder("many");
        Files.createDirectories(new File(root, "src/deep").toPath());
        Files.createDirectories(new File(root, "target").toPath());
        Files.write(new File(root, "src/deep/Requested.java").toPath(), "class Requested {}".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(root, "target/Requested.java").toPath(), new byte[0]);
        ProjectAgentTools tools = new ProjectAgentTools(100);
        assertTrue(tools.findFiles(root, "requested.java").contains("src/deep/Requested.java"));
        assertTrue(tools.findFiles(root, "target/Requested.java").contains("target/Requested.java"));
    }

    @Test
    public void streamsLargeFilePastSizeLimitAndReadsLaterFiles() throws Exception {
        File root = temporaryFolder.newFolder("large");
        StringBuilder large = new StringBuilder();
        for (int i = 1; i <= 10000; i++) large.append("第").append(i).append("行数据\n");
        Files.write(new File(root, "large.txt").toPath(), large.toString().getBytes(java.nio.charset.Charset.forName("GB18030")));
        Files.write(new File(root, "second.txt").toPath(), "必须读到第二个文件".getBytes(StandardCharsets.UTF_8));
        ProjectAgentTools tools = new ProjectAgentTools(100, 1000);
        String page = tools.readFileRange(root, "large.txt", 9000, 9002);
        assertTrue(page.contains("9000: 第9000行数据"));
        assertTrue(page.contains("NEXT_LINE=9003"));
        String batch = tools.readFiles(root, Arrays.asList("large.txt", "second.txt"));
        assertTrue(batch.contains("必须读到第二个文件"));
        assertTrue(batch.contains("NEXT_LINE="));
    }

    @Test
    public void failedFileDoesNotAbortBatchAndPendingPathsAreExplicit() throws Exception {
        File root = temporaryFolder.newFolder("batch");
        Files.write(new File(root, "unsupported.bin").toPath(), new byte[]{0, 1, 2});
        Files.write(new File(root, "ok.txt").toPath(), "good".getBytes(StandardCharsets.UTF_8));
        String result = new ProjectAgentTools(100).readFiles(root,
                Arrays.asList("unsupported.bin", "ok.txt", "ok.txt", "ok.txt", "ok.txt", "last.txt"));
        assertTrue(result.contains("READ_FAILED"));
        assertTrue(result.contains("good"));
        assertTrue(result.contains("PENDING_PATHS=[last.txt]"));
    }

    @Test
    public void streamsUtf16AndRefusesOutsideProject() throws Exception {
        File root = temporaryFolder.newFolder("unicode");
        Files.write(new File(root, "unicode.txt").toPath(), "中文\n第二行".getBytes(StandardCharsets.UTF_16));
        ProjectAgentTools tools = new ProjectAgentTools(1);
        assertTrue(tools.readFileRange(root, "unicode.txt", 2, 2).contains("2: 第二行"));
        assertTrue(tools.readFileRange(root, "../outside.txt", 1, 2).contains("SKIP"));
    }

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void listsProjectTreeWhileIgnoringBuildFolders() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File src = new File(root, "src");
        assertTrue(src.mkdir());
        Files.write(new File(src, "App.java").toPath(),
                "class App {}".getBytes(StandardCharsets.UTF_8));
        File target = new File(root, "target");
        assertTrue(target.mkdir());
        Files.write(new File(target, "Generated.java").toPath(),
                "class Generated {}".getBytes(StandardCharsets.UTF_8));

        String tree = new ProjectAgentTools(200000L).listProjectTree(root, 3, 20);

        assertTrue(tree.contains("[D] ."));
        assertTrue(tree.contains("src/"));
        assertTrue(tree.contains("App.java"));
        assertFalse(tree.contains("target"));
        assertFalse(tree.contains("Generated.java"));
    }

    @Test
    public void readsAndSearchesFilesInsideProject() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File src = new File(root, "src");
        assertTrue(src.mkdir());
        Files.write(new File(src, "LoginController.java").toPath(),
                "class LoginController { void login() {} }".getBytes(StandardCharsets.UTF_8));

        ProjectAgentTools tools = new ProjectAgentTools(200000L);

        String content = tools.readFiles(root, Arrays.asList("src/LoginController.java"));
        assertTrue(content.contains("=== FILE src/LoginController.java ==="));
        assertTrue(content.contains("void login()"));

        String search = tools.searchText(root, "login");
        assertTrue(search.contains("src/LoginController.java"));
        assertTrue(search.contains("line 1:"));
        assertTrue(search.contains("void login()"));
    }

    @Test
    public void acceptsModelPathThatIncludesProjectRootName() throws Exception {
        File root = temporaryFolder.newFolder("test");
        Files.write(new File(root, "2048.html").toPath(),
                "<html>2048</html>".getBytes(StandardCharsets.UTF_8));

        String content = new ProjectAgentTools(200000L).readFiles(root, Arrays.asList("test/2048.html"));

        assertTrue(content.contains("=== FILE 2048.html ==="));
        assertTrue(content.contains("<html>2048</html>"));
    }

    @Test
    public void findsFilesByGlobWhileIgnoringBuildFolders() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File docs = new File(root, "docs");
        assertTrue(docs.mkdir());
        Files.write(new File(root, "a.txt").toPath(), "a".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(docs, "b.txt").toPath(), "b".getBytes(StandardCharsets.UTF_8));
        File target = new File(root, "target");
        assertTrue(target.mkdir());
        Files.write(new File(target, "ignored.txt").toPath(), "x".getBytes(StandardCharsets.UTF_8));

        String matches = new ProjectAgentTools(200000L).findFiles(root, "**/*.txt");

        assertTrue(matches.contains("a.txt"));
        assertTrue(matches.contains("docs/b.txt"));
        assertFalse(matches.contains("target/ignored.txt"));
    }

    @Test
    public void summarizesProjectShape() throws Exception {
        File root = temporaryFolder.newFolder("summary-project");
        File src = new File(root, "src");
        assertTrue(src.mkdir());
        File main = new File(src, "Main.java");
        Files.write(main.toPath(), "class Main {}".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(root, "pom.xml").toPath(), "<project/>".getBytes(StandardCharsets.UTF_8));
        File target = new File(root, "target");
        assertTrue(target.mkdir());
        Files.write(new File(target, "Ignored.java").toPath(), "class Ignored {}".getBytes(StandardCharsets.UTF_8));

        String summary = new ProjectAgentTools(200000L).projectSummary(root);

        assertTrue(summary.contains("=== PROJECT SUMMARY ==="));
        assertTrue(summary.contains(".java: 1"));
        assertTrue(summary.contains(".xml: 1"));
        assertTrue(summary.contains("pom.xml"));
        assertTrue(summary.contains("src/"));
        assertTrue(summary.contains("src/Main.java"));
        assertFalse(summary.contains("Ignored.java"));
    }

    @Test
    public void readsFileLineRange() throws Exception {
        File root = temporaryFolder.newFolder("project");
        Files.write(new File(root, "App.java").toPath(),
                "line1\nline2\nline3\nline4".getBytes(StandardCharsets.UTF_8));

        String range = new ProjectAgentTools(200000L).readFileRange(root, "App.java", 2, 3);

        assertTrue(range.contains("=== FILE RANGE App.java lines 2-3 ==="));
        assertFalse(range.contains("1: line1"));
        assertTrue(range.contains("2: line2"));
        assertTrue(range.contains("3: line3"));
        assertFalse(range.contains("4: line4"));
    }

    @Test
    public void readsAroundTextMatchesWithContextLines() throws Exception {
        File root = temporaryFolder.newFolder("around-project");
        Files.write(new File(root, "Service.java").toPath(),
                ("line1\n"
                        + "line2 before\n"
                        + "line3 login here\n"
                        + "line4 after\n"
                        + "line5\n").getBytes(StandardCharsets.UTF_8));

        String around = new ProjectAgentTools(200000L)
                .readAroundText(root, Arrays.asList("Service.java"), "login", 1);

        assertTrue(around.contains("=== MATCH Service.java lines 2-4 ==="));
        assertFalse(around.contains("1: line1"));
        assertTrue(around.contains("2: line2 before"));
        assertTrue(around.contains("3: line3 login here"));
        assertTrue(around.contains("4: line4 after"));
        assertFalse(around.contains("5: line5"));
    }

    @Test
    public void extractsFileOutlineForCommonDeclarations() throws Exception {
        File root = temporaryFolder.newFolder("outline-project");
        File src = new File(root, "src");
        assertTrue(src.mkdir());
        Files.write(new File(src, "Demo.java").toPath(),
                ("public class Demo {\n"
                        + "    public void save(String name) {}\n"
                        + "    private int count() { return 1; }\n"
                        + "}\n").getBytes(StandardCharsets.UTF_8));
        Files.write(new File(root, "app.js").toPath(),
                ("export function run() {}\n"
                        + "const load = async () => true;\n").getBytes(StandardCharsets.UTF_8));

        String outline = new ProjectAgentTools(200000L)
                .fileOutline(root, Arrays.asList("src/Demo.java", "app.js"));

        assertTrue(outline.contains("=== OUTLINE src/Demo.java ==="));
        assertTrue(outline.contains("1: public class Demo"));
        assertTrue(outline.contains("2: public void save"));
        assertTrue(outline.contains("3: private int count"));
        assertTrue(outline.contains("=== OUTLINE app.js ==="));
        assertTrue(outline.contains("1: export function run"));
        assertTrue(outline.contains("2: const load"));
    }

    @Test
    public void readsSymbolBlockByName() throws Exception {
        File root = temporaryFolder.newFolder("symbol-project");
        File src = new File(root, "src");
        assertTrue(src.mkdir());
        Files.write(new File(src, "Demo.java").toPath(),
                ("public class Demo {\n"
                        + "    public void save(String name) {\n"
                        + "        validate(name);\n"
                        + "    }\n"
                        + "    public void delete() {}\n"
                        + "}\n").getBytes(StandardCharsets.UTF_8));

        String symbol = new ProjectAgentTools(200000L)
                .readSymbol(root, Arrays.asList("src/Demo.java"), "save");

        assertTrue(symbol.contains("=== SYMBOL src/Demo.java lines 2-4 ==="));
        assertTrue(symbol.contains("2:     public void save"));
        assertTrue(symbol.contains("3:         validate(name);"));
        assertFalse(symbol.contains("delete()"));
    }

    @Test
    public void truncatesLargeToolReadResultsWithGuidance() throws Exception {
        File root = temporaryFolder.newFolder("large-project");
        StringBuilder content = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            content.append("0123456789");
        }
        Files.write(new File(root, "Large.txt").toPath(), content.toString().getBytes(StandardCharsets.UTF_8));

        String result = new ProjectAgentTools(200000L, 1000).readFiles(root, Arrays.asList("Large.txt"));

        assertTrue(result.contains("本行过长"));
        assertTrue(result.contains("本行未完整读取"));
        assertTrue(result.length() < 1200);
    }

    @Test
    public void reportsMissingToolArguments() throws Exception {
        File root = temporaryFolder.newFolder("project");
        ProjectAgentTools tools = new ProjectAgentTools(200000L);

        assertTrue(tools.readFiles(root, null).contains("No file paths"));
        assertTrue(tools.searchText(root, "").contains("No search query"));
    }
}
