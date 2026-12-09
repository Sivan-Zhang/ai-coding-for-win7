package com.company.aicoding.config;

import com.company.aicoding.account.RememberedCredential;
import com.company.aicoding.database.DatabaseConnectionProfile;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class DatabaseConnectionHistory {
    private static final int LIMIT = 20;

    private DatabaseConnectionHistory() {}

    private static Path path() {
        return AppConfig.DEFAULT_FILE.toPath().resolveSibling("database-history.properties");
    }

    public static List<Entry> load() throws IOException {
        Properties stored = new Properties();
        try (InputStream input = Files.newInputStream(path())) {
            stored.load(input);
        } catch (NoSuchFileException ex) {
            return Collections.emptyList();
        }
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < LIMIT; i++) {
            String prefix = i + ".";
            Properties fields = new Properties();
            for (String key : stored.stringPropertyNames()) {
                if (key.startsWith(prefix)) fields.setProperty(key.substring(prefix.length()), stored.getProperty(key));
            }
            if (fields.containsKey("db.jdbcUrl")) entries.add(new Entry(fields, i + 1));
        }
        return entries;
    }

    public static synchronized void remember(AppConfig selected, AppConfig previous) throws IOException {
        Properties current = new Properties();
        selected.writeDatabaseProperties(current);
        List<Properties> entries = new ArrayList<>();
        entries.add(current);
        for (Entry entry : load()) {
            if (!sameConnection(current, entry.fields)) entries.add(entry.fields);
        }
        if (Files.notExists(path()) && !previous.getDatabaseJdbcUrl().isEmpty()) {
            Properties old = new Properties();
            previous.writeDatabaseProperties(old);
            if (entries.stream().noneMatch(fields -> sameConnection(fields, old))) entries.add(1, old);
        }
        write(entries);
    }

    public static synchronized List<Entry> remove(Entry selected) throws IOException {
        List<Properties> remaining = new ArrayList<>();
        for (Entry entry : load()) {
            if (!sameConnection(entry.fields, selected.fields)) remaining.add(entry.fields);
        }
        write(remaining);
        return load();
    }

    private static void write(List<Properties> entries) throws IOException {
        Properties stored = new Properties();
        for (int i = 0; i < Math.min(entries.size(), LIMIT); i++) {
            Properties fields = entries.get(i);
            for (String key : fields.stringPropertyNames()) stored.setProperty(i + "." + key, fields.getProperty(key));
        }
        Path target = path();
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), "database-history-", ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temp)) {
                stored.store(output, "Database connection history");
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static boolean sameConnection(Properties first, Properties second) {
        for (String key : Arrays.asList("db.type", "db.jdbcUrl", "db.username", "db.role", "db.schema")) {
            if (!Objects.equals(first.getProperty(key), second.getProperty(key))) return false;
        }
        return true;
    }

    public static final class Entry {
        private final Properties fields;
        private final int index;

        private Entry(Properties fields, int index) {
            this.fields = fields;
            this.index = index;
        }

        public AppConfig configuration() throws IOException {
            Properties values = new Properties();
            values.putAll(fields);
            String encrypted = (String) values.remove("db.passwordProtected");
            if (encrypted != null) values.setProperty("db.password", RememberedCredential.unprotectText(encrypted));
            return AppConfig.fromProperties(values);
        }

        @Override public String toString() {
            DatabaseConnectionProfile profile = DatabaseConnectionProfile.fromStored(
                    fields.getProperty("db.type", ""), fields.getProperty("db.driverClass", ""),
                    fields.getProperty("db.driverJar", ""), fields.getProperty("db.jdbcUrl", ""));
            String host = profile.getHost();
            String remark = fields.getProperty("db.remark", "").trim();
            return index + " · " + (remark.isEmpty() ? "" : remark + " · ") + profile.getType() + " · " + fields.getProperty("db.username", "")
                    + (host.isEmpty() ? "" : " @ " + host + ":" + profile.getPort() + "/" + profile.getTarget())
                    + " · " + fields.getProperty("db.role", "NORMAL");
        }
    }
}
