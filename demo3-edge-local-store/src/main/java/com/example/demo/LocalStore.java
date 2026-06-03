package com.example.demo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class LocalStore {
    private final Path dataDir;
    private final Path jobsFile;
    private final Path outboxFile;

    public LocalStore(Path dataDir) {
        this.dataDir = dataDir;
        this.jobsFile = dataDir.resolve("jobs.tsv");
        this.outboxFile = dataDir.resolve("outbox.tsv");
        ensureFiles();
    }

    public synchronized void saveJobStatus(String jobId, String deviceId, String status, String detail) {
        append(jobsFile, String.join("\t", Instant.now().toString(), jobId, deviceId, status, safe(detail)));
    }

    public synchronized void addOutbox(String jobId, String deviceId, String resultText) {
        append(outboxFile, String.join("\t", "UNSENT", Instant.now().toString(), jobId, deviceId, safe(resultText)));
    }

    public synchronized List<OutboxItem> findUnsentOutbox() {
        List<OutboxItem> items = new ArrayList<>();
        for (String line : readAll(outboxFile)) {
            String[] columns = line.split("\t", 5);
            if (columns.length == 5 && columns[0].equals("UNSENT")) {
                items.add(new OutboxItem(columns[2], columns[3], columns[4]));
            }
        }
        return items;
    }

    public synchronized void markOutboxSent(String jobId) {
        List<String> updated = new ArrayList<>();
        for (String line : readAll(outboxFile)) {
            String[] columns = line.split("\t", 5);
            if (columns.length == 5 && columns[0].equals("UNSENT") && columns[2].equals(jobId)) {
                updated.add(String.join("\t", "SENT", columns[1], columns[2], columns[3], columns[4]));
            } else {
                updated.add(line);
            }
        }
        writeAll(outboxFile, updated);
    }

    public Path jobsFile() {
        return jobsFile;
    }

    public Path outboxFile() {
        return outboxFile;
    }

    private void ensureFiles() {
        try {
            Files.createDirectories(dataDir);
            if (!Files.exists(jobsFile)) Files.createFile(jobsFile);
            if (!Files.exists(outboxFile)) Files.createFile(outboxFile);
        } catch (IOException e) {
            throw new RuntimeException("LocalStore initialization failed", e);
        }
    }

    private void append(Path file, String line) {
        try {
            Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new RuntimeException("Failed to append to " + file, e);
        }
    }

    private List<String> readAll(Path file) {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read " + file, e);
        }
    }

    private void writeAll(Path file, List<String> lines) {
        try {
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Failed to write " + file, e);
        }
    }

    private String safe(String value) {
        if (value == null) return "";
        return value.replace("\t", " ").replace("\r", " ").replace("\n", " ");
    }

    public record OutboxItem(String jobId, String deviceId, String resultText) {}
}
