package com.company.aicoding.integration;

import com.company.aicoding.ai.OpenAiCompatibleClient;
import com.company.aicoding.apply.BackupService;
import com.company.aicoding.apply.ChangeValidator;
import com.company.aicoding.config.AppConfig;
import com.company.aicoding.model.AiChangeResponse;
import com.company.aicoding.model.SelectedFile;
import com.company.aicoding.project.FileContextReader;
import com.company.aicoding.project.FileNode;
import com.company.aicoding.project.ProjectScanner;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class EndToEndWorkflowTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private HttpServer server;

    @After
    public void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    public void runsLocalV1WorkflowWithMockOpenAiApi() throws Exception {
        File project = temporaryFolder.newFolder("demo-project");
        File sourceDir = new File(project, "src/main/java/example");
        assertTrue(sourceDir.mkdirs());
        File controller = new File(sourceDir, "UserController.java");
        File service = new File(sourceDir, "UserService.java");
        File ignoredClass = new File(sourceDir, "UserController.class");
        Files.write(controller.toPath(), "class UserController {\n    void save(String name) {}\n}\n".getBytes(StandardCharsets.UTF_8));
        Files.write(service.toPath(), "class UserService {}\n".getBytes(StandardCharsets.UTF_8));
        Files.write(ignoredClass.toPath(), "binary".getBytes(StandardCharsets.UTF_8));

        final AtomicReference<String> requestBody = new AtomicReference<String>();
        startMockServer(requestBody);

        FileNode root = new ProjectScanner().scan(project);
        FileNode selectedController = find(root, "src/main/java/example/UserController.java");
        assertNotNull(selectedController);
        assertNotNull(find(root, "src/main/java/example/UserController.class"));

        List<FileNode> selectedNodes = new ArrayList<FileNode>();
        selectedNodes.add(selectedController);
        selectedNodes.add(find(root, "src/main/java/example/UserController.class"));
        List<SelectedFile> selectedFiles = new FileContextReader(project, 200000L, 800000L)
                .readSelectedFiles(selectedNodes);

        AppConfig config = new AppConfig("http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "", "Qwen3-32B", 30, 0.2d, 8192, true, 200000L, 800000L);
        AiChangeResponse response = new OpenAiCompatibleClient(config)
                .generateChanges("给 save 方法增加参数校验", selectedFiles);
        new ChangeValidator(project).bindAndValidate(response.getChanges(), selectedFiles);

        BackupService backupService = new BackupService();
        backupService.applyChanges(response.getChanges());

        assertTrue(requestBody.get().contains("给 save 方法增加参数校验"));
        assertTrue(requestBody.get().contains("src/main/java/example/UserController.java"));
        assertTrue(requestBody.get().contains("\"chat_template_kwargs\":{\"enable_thinking\":false}"));
        assertEquals("class UserController {\n    void save(String name) {\n        if (name == null) throw new IllegalArgumentException(\"name\");\n    }\n}\n",
                read(controller));
        assertEquals("class UserService {}\n", read(service));
        assertTrue(backupService.findBackups(project).size() == 1);

        backupService.restoreLatestBackup(response.getChanges().get(0));

        assertEquals("class UserController {\n    void save(String name) {}\n}\n", read(controller));
    }

    private void startMockServer(final AtomicReference<String> requestBody) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                requestBody.set(read(exchange.getRequestBody()));
                String content = "{\"summary\":\"added validation\",\"changes\":[{\"path\":\"src/main/java/example/UserController.java\",\"newContent\":\"class UserController {\\n    void save(String name) {\\n        if (name == null) throw new IllegalArgumentException(\\\"name\\\");\\n    }\\n}\\n\"}]}";
                String response = "{\"choices\":[{\"message\":{\"content\":\"" + escapeJson(content) + "\"}}]}";
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                OutputStream outputStream = exchange.getResponseBody();
                try {
                    outputStream.write(bytes);
                } finally {
                    outputStream.close();
                }
            }
        });
        server.start();
    }

    private FileNode find(FileNode node, String relativePath) {
        if (relativePath.equals(node.getRelativePath())) {
            return node;
        }
        for (FileNode child : node.getChildren()) {
            FileNode found = find(child, relativePath);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private String read(InputStream inputStream) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int length;
        while ((length = inputStream.read(buffer)) >= 0) {
            outputStream.write(buffer, 0, length);
        }
        return new String(outputStream.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
