package com.company.aicoding.ui;

import com.sun.net.httpserver.HttpServer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.Assert.*;

public class KnowledgeVectorUpdateTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void manualUpdateRefreshesSourcesWhenEmbeddingsAreUnavailable() throws Exception {
        Path library = temp.newFolder().toPath();
        Files.write(library.resolve("retrieval.properties"),"embedding.url=http://127.0.0.1:0/embeddings".getBytes(StandardCharsets.US_ASCII));
        Path source = temp.newFile("policy.txt").toPath();
        Files.write(source, Collections.singleton("Initial policy"), StandardCharsets.UTF_8);
        KnowledgeLibrary.Document document = KnowledgeLibrary.importFile(library, source.toFile(), "制度");
        Files.write(source, Collections.singleton("Amended policy text"), StandardCharsets.UTF_8);
        KnowledgeIndex.updateNow(library);
        Path snapshot = library.resolve(document.id + ".txt");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!new String(Files.readAllBytes(snapshot), StandardCharsets.UTF_8).contains("Amended")
                && System.nanoTime() < deadline) {
            Thread.sleep(30);
        }
        assertTrue(new String(Files.readAllBytes(snapshot), StandardCharsets.UTF_8).contains("Amended"));
        assertFalse(Files.exists(library.resolve("vectors-v2")));
    }

    @Test public void importBuildsInBackgroundAndOnlyEditedTextNeedsEmbedding() throws Exception {
        Path library = temp.newFolder().toPath();
        Path handbook = temp.newFile("handbook.txt").toPath();
        Path schedule = temp.newFile("schedule.txt").toPath();
        Files.write(handbook, Collections.singleton("Original handbook procedure"), StandardCharsets.UTF_8);
        Files.write(schedule, Collections.singleton("Weekly maintenance schedule"), StandardCharsets.UTF_8);
        Set<String> submitted = ConcurrentHashMap.newKeySet();
        java.util.concurrent.atomic.AtomicBoolean rotateModel = new java.util.concurrent.atomic.AtomicBoolean();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/embeddings", exchange -> {
            try {
                com.fasterxml.jackson.databind.JsonNode request = RetrievalModels.json.readTree(exchange.getRequestBody());
                if ("missing-model".equals(request.path("model").asText())) {
                    exchange.sendResponseHeaders(404,-1);
                    return;
                }
                com.fasterxml.jackson.databind.JsonNode input = request.path("input");
                com.fasterxml.jackson.databind.node.ObjectNode response = RetrievalModels.json.createObjectNode();
                response.put("model","same-gateway-alias");
                com.fasterxml.jackson.databind.node.ArrayNode vectors = response.putArray("data");
                for (int i = 0; i < input.size(); i++) {
                    String text=input.get(i).asText().trim();
                    if(!KnowledgeIndex.MODEL_PROBE.equals(text))submitted.add(text);
                    boolean switched=rotateModel.get();
                    vectors.addObject().put("index", i).putArray("embedding").add(switched?0.0:1.0).add(switched?1.0:0.0);
                }
                byte[] payload = RetrievalModels.json.writeValueAsBytes(response);
                exchange.sendResponseHeaders(200, payload.length);
                exchange.getResponseBody().write(payload);
            } finally { exchange.close(); }
        });
        java.util.concurrent.atomic.AtomicBoolean rerankAvailable = new java.util.concurrent.atomic.AtomicBoolean(true);
        server.createContext("/rerank", exchange -> {
            try {
                if (!rerankAvailable.get()) {
                    exchange.sendResponseHeaders(503, -1);
                    return;
                }
                com.fasterxml.jackson.databind.JsonNode request = RetrievalModels.json.readTree(exchange.getRequestBody());
                if ("missing-model".equals(request.path("model").asText())) {
                    exchange.sendResponseHeaders(404,-1);
                    return;
                }
                int size = request.path("documents").size();
                com.fasterxml.jackson.databind.node.ObjectNode response = RetrievalModels.json.createObjectNode();
                com.fasterxml.jackson.databind.node.ArrayNode results = response.putArray("results");
                for (int i = 0; i < size; i++) results.addObject().put("index",i);
                byte[] payload = RetrievalModels.json.writeValueAsBytes(response);
                exchange.sendResponseHeaders(200,payload.length);
                exchange.getResponseBody().write(payload);
            } finally { exchange.close(); }
        });
        server.start();

        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            Files.write(library.resolve("retrieval.properties"),
                    ("embedding.url=" + base + "/embeddings\nrerank.url=" + base + "/rerank\n")
                            .getBytes(StandardCharsets.US_ASCII));
            KnowledgeLibrary.Document imported = KnowledgeLibrary.importFile(library, handbook.toFile(), "制度");
            KnowledgeLibrary.importFile(library, schedule.toFile(), "日程");
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!KnowledgeIndex.progress.equals("向量索引已就绪：2 个片段") && System.nanoTime() < deadline) {
                Thread.sleep(30);
            }
            assertEquals("向量索引已就绪：2 个片段", KnowledgeIndex.progress);
            assertTrue(submitted.contains("Original handbook procedure"));
            assertTrue(submitted.contains("Weekly maintenance schedule"));

            // Switch to a copied library to force an index reload with a cold in-memory cache.
            Path reopened = temp.newFolder().toPath();
            try(Stream<Path> paths = Files.walk(library)) {
                for(Path path : (Iterable<Path>) paths::iterator) {
                    Path destination = reopened.resolve(library.relativize(path));
                    if(Files.isDirectory(path))Files.createDirectories(destination);
                    else Files.copy(path, destination, StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
            submitted.clear();
            KnowledgeIndex.Result result = KnowledgeIndex.search(reopened, "handbook", true);
            assertTrue(result.status, result.status.contains("+ 向量"));
            assertEquals(Collections.singleton("handbook"), submitted);
            assertTrue(result.citations.stream().anyMatch(c -> c.documentId.equals(imported.id)));

            Files.write(handbook, Collections.singleton("Revised handbook procedure"), StandardCharsets.UTF_8);
            Files.setLastModifiedTime(handbook, FileTime.fromMillis(System.currentTimeMillis() + 2000));
            submitted.clear();
            result = KnowledgeIndex.search(reopened, "Revised", true);
            assertTrue(result.context.contains("Revised handbook procedure"));
            assertFalse(result.context.contains("Original handbook procedure"));
            assertTrue(submitted.contains("Revised handbook procedure"));
            assertFalse(submitted.contains("Weekly maintenance schedule"));
            assertEquals(2, submitted.size());
            assertEquals("制度", KnowledgeLibrary.metadata(reopened, reopened.resolve(imported.id + ".txt")).group);

            Path config = reopened.resolve("retrieval.properties");
            String priorConfig = new String(Files.readAllBytes(config), StandardCharsets.US_ASCII);
            Files.write(config, (priorConfig + "rerank.model=another-reranker\n").getBytes(StandardCharsets.US_ASCII));
            submitted.clear();
            KnowledgeIndex.search(reopened, "Revised", true);
            assertEquals(Collections.singleton("Revised"), submitted);

            Files.write(config, (priorConfig + "embedding.model=another-encoder\n").getBytes(StandardCharsets.US_ASCII));
            submitted.clear();
            KnowledgeIndex.search(reopened, "Revised", true);
            assertTrue(submitted.contains("Revised handbook procedure"));
            assertTrue(submitted.contains("Weekly maintenance schedule"));
            try(Stream<Path> modelIndexes = Files.list(reopened.resolve("vectors-v2"))) {
                assertEquals(2, modelIndexes.count());
            }

            rotateModel.set(true);
            submitted.clear();
            result = KnowledgeIndex.search(reopened, "Revised", true);
            assertTrue(result.status,result.status.contains("+ 向量 + 重排"));
            assertTrue(submitted.contains("Revised handbook procedure"));
            assertTrue(submitted.contains("Weekly maintenance schedule"));
            submitted.clear();
            KnowledgeIndex.search(reopened, "Revised", true);
            assertEquals(Collections.singleton("Revised"),submitted);

            Files.write(config,(priorConfig+"embedding.model=missing-model\nrerank.model=missing-model\n").getBytes(StandardCharsets.US_ASCII));
            result = KnowledgeIndex.search(reopened, "Revised", true);
            assertTrue(result.status,result.status.contains("嵌入使用网关默认模型"));
            assertTrue(result.status,result.status.contains("重排使用网关默认模型"));

            rerankAvailable.set(false);
            result = KnowledgeIndex.search(reopened, "Revised", true);
            assertTrue(result.status, result.status.contains("BM25（重排不可用"));
            assertEquals(1,result.citations.size());
            assertTrue(result.citations.get(0).excerpt.contains("Revised handbook procedure"));
        } finally { server.stop(0); }
    }
}
