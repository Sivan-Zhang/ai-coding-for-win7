package com.company.aicoding.config;

import com.company.aicoding.account.RememberedCredential;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Properties;

/** Local model connections. Each model and endpoint pair keeps its most recently saved key. */
public final class ModelConnectionHistory {
    private static final int LIMIT = 40;
    private static final Path FILE = AppConfig.DEFAULT_FILE.toPath().resolveSibling("model-history.properties");

    private ModelConnectionHistory() {}

    public static List<Entry> load() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(FILE)) {
            properties.load(input);
        } catch (NoSuchFileException ex) {
            return new ArrayList<>();
        } catch (IllegalArgumentException ex) {
            throw new IOException("模型历史格式损坏", ex);
        }
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < LIMIT; i++) {
            String prefix = i + ".";
            Entry entry = new Entry(properties.getProperty(prefix + "model", ""),
                    properties.getProperty(prefix + "url", ""), properties.getProperty(prefix + "protectedKey", ""));
            if (!entry.model.isEmpty() && !entry.url.isEmpty()) entries.add(entry);
        }
        return entries;
    }

    public static synchronized void remember(AppConfig next, AppConfig previous) throws IOException {
        List<Entry> entries = load();
        if (matches(next, previous) && entries.stream().anyMatch(entry -> entry.matches(next))) return;
        add(entries, previous);
        add(entries, next);
        write(entries);
    }

    private static boolean matches(AppConfig first, AppConfig second) {
        return first.getModel().equals(second.getModel())
                && first.getApiBaseUrl().equals(second.getApiBaseUrl())
                && first.getApiKey().equals(second.getApiKey());
    }

    private static void add(List<Entry> entries, AppConfig config) throws IOException {
        if (config.getModel().isEmpty() || config.getApiBaseUrl().isEmpty()) return;
        String key = config.getApiKey();
        Entry entry = new Entry(config.getModel(), config.getApiBaseUrl(),
                key.isEmpty() ? "" : RememberedCredential.protectText(key));
        entries.remove(entry);
        entries.add(0, entry);
    }

    public static synchronized void remove(Entry entry) throws IOException {
        List<Entry> entries = load();
        if (entries.remove(entry)) write(entries);
    }

    private static void write(List<Entry> entries) throws IOException {
        Properties properties = new Properties();
        for (int i = 0; i < Math.min(entries.size(), LIMIT); i++) {
            Entry entry = entries.get(i);
            properties.setProperty(i + ".model", entry.model);
            properties.setProperty(i + ".url", entry.url);
            if (!entry.protectedKey.isEmpty()) properties.setProperty(i + ".protectedKey", entry.protectedKey);
        }
        Files.createDirectories(FILE.getParent());
        Path temp = Files.createTempFile(FILE.getParent(), "model-history-", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temp)) {
                properties.store(out, "Dongyao Lingxi model history");
            }
            try {
                Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static Entry current(AppConfig config) {
        if (config.getModel().isEmpty() || config.getApiBaseUrl().isEmpty()) return null;
        return new Entry(config.getModel(), config.getApiBaseUrl(), "");
    }

    public static final class Entry {
        private final String model;
        private final String url;
        private final String protectedKey;

        private Entry(String model, String url, String protectedKey) {
            this.model = model;
            this.url = url;
            this.protectedKey = protectedKey;
        }

        public String getModel() { return model; }
        @Override public String toString() { return model + "  ·  " + endpointLabel(); }

        public String endpointLabel() {
            try {
                URI endpoint = URI.create(url);
                return new URI(endpoint.getScheme(), null, endpoint.getHost(), endpoint.getPort(),
                        endpoint.getPath(), null, null).toString();
            } catch (IllegalArgumentException | java.net.URISyntaxException ex) {
                return "API 地址";
            }
        }

        public boolean matches(AppConfig config) {
            return model.equals(config.getModel()) && url.equals(config.getApiBaseUrl());
        }

        public AppConfig applyTo(AppConfig config) throws IOException {
            String key;
            try {
                key = protectedKey.isEmpty() ? "" : RememberedCredential.unprotectText(protectedKey);
            } catch (IOException | IllegalArgumentException ex) {
                throw new IOException("此模型的 API Key 无法读取，请在模型设置中重新填写。", ex);
            }
            return config.withModelConnection(url, key, model);
        }

        @Override public boolean equals(Object value) {
            if (!(value instanceof Entry)) return false;
            Entry other = (Entry) value;
            return model.equals(other.model) && url.equals(other.url);
        }

        @Override public int hashCode() {
            return Objects.hash(model, url);
        }
    }
}
