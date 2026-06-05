package com.example.demo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

    public synchronized boolean jobAlreadyExists(String jobId) {
        for (String line : readAll(jobsFile)) {
            String[] columns = line.split("\t", 5);
            if (columns.length >= 2 && columns[1].equals(jobId)) {
                return true;
            }
        }
        return false;
    }

    public synchronized void addOutbox(String jobId, String deviceId, String resultText) {
        // columns:
        // status, createdAt, jobId, deviceId, attempts, nextRetryAt, lastError, resultText
        append(outboxFile, String.join("\t",
                "UNSENT",
                Instant.now().toString(),
                jobId,
                deviceId,
                "0",
                Instant.EPOCH.toString(),
                "",
                safe(resultText)
        ));
    }

    public synchronized List<OutboxItem> findRetryableOutbox(Instant now) {
        List<OutboxItem> items = new ArrayList<>();
        for (String line : readAll(outboxFile)) {
            parseOutboxLine(line).ifPresent(item -> {
                if (item.status().equals("UNSENT") && !item.nextRetryAt().isAfter(now)) {
                    items.add(item);
                }
            });
        }
        return items;
    }

    public synchronized long countUnsentOutbox() {
        return readAll(outboxFile).stream()
                .map(this::parseOutboxLine)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(item -> item.status().equals("UNSENT"))
                .count();
    }

    public synchronized void markOutboxSent(String jobId) {
        updateOutbox(jobId, item -> item.withStatus("SENT").withLastError(""));
    }

    public synchronized void markOutboxRetryLater(String jobId, String error, Instant nextRetryAt) {
        updateOutbox(jobId, item -> item
                .withStatus("UNSENT")
                .withAttempts(item.attempts() + 1)
                .withNextRetryAt(nextRetryAt)
                .withLastError(error)
        );
    }

    public Path jobsFile() {
        return jobsFile;
    }

    public Path outboxFile() {
        return outboxFile;
    }

    private void updateOutbox(String jobId, java.util.function.Function<OutboxItem, OutboxItem> updater) {
        List<String> updated = new ArrayList<>();
        for (String line : readAll(outboxFile)) {
            Optional<OutboxItem> parsed = parseOutboxLine(line);
            if (parsed.isPresent() && parsed.get().jobId().equals(jobId) && parsed.get().status().equals("UNSENT")) {
                updated.add(toLine(updater.apply(parsed.get())));
            } else {
                updated.add(line);
            }
        }
        writeAll(outboxFile, updated);
    }

    private Optional<OutboxItem> parseOutboxLine(String line) {
        String[] columns = line.split("\t", 8);
        if (columns.length != 8) return Optional.empty();
        try {
            return Optional.of(new OutboxItem(
                    columns[0],
                    Instant.parse(columns[1]),
                    columns[2],
                    columns[3],
                    Integer.parseInt(columns[4]),
                    Instant.parse(columns[5]),
                    columns[6],
                    columns[7]
            ));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private String toLine(OutboxItem item) {
        return String.join("\t",
                item.status(),
                item.createdAt().toString(),
                item.jobId(),
                item.deviceId(),
                String.valueOf(item.attempts()),
                item.nextRetryAt().toString(),
                safe(item.lastError()),
                safe(item.resultText())
        );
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

    public record OutboxItem(
            String status,
            Instant createdAt,
            String jobId,
            String deviceId,
            int attempts,
            Instant nextRetryAt,
            String lastError,
            String resultText
    ) {
        public OutboxItem withStatus(String status) {
            return new OutboxItem(status, createdAt, jobId, deviceId, attempts, nextRetryAt, lastError, resultText);
        }
        public OutboxItem withAttempts(int attempts) {
            return new OutboxItem(status, createdAt, jobId, deviceId, attempts, nextRetryAt, lastError, resultText);
        }
        public OutboxItem withNextRetryAt(Instant nextRetryAt) {
            return new OutboxItem(status, createdAt, jobId, deviceId, attempts, nextRetryAt, lastError, resultText);
        }
        public OutboxItem withLastError(String lastError) {
            return new OutboxItem(status, createdAt, jobId, deviceId, attempts, nextRetryAt, lastError, resultText);
        }
    }
}
