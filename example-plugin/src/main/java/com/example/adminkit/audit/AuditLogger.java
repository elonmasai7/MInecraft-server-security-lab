package com.example.adminkit.audit;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;

public final class AuditLogger implements AutoCloseable {

    private final Path logPath;
    private final Logger fallbackLogger;

    public AuditLogger(Path logPath, Logger fallbackLogger) {
        this.logPath = logPath;
        this.fallbackLogger = fallbackLogger;
        ensureFileExists();
    }

    public synchronized void logAction(String actorName, String action, String target, String outcome, String detail) {
        writeLine(formatLine(actorName, action, target, outcome, detail));
    }

    public synchronized void logSystemEvent(String message) {
        writeLine(Instant.now() + " | SYSTEM | " + sanitize(message));
    }

    public synchronized List<String> tail(int count) {
        try {
            List<String> allLines = Files.readAllLines(logPath);
            int from = Math.max(0, allLines.size() - count);
            return allLines.subList(from, allLines.size());
        } catch (IOException e) {
            fallbackLogger.warning("AdminKit: could not read audit log: " + e.getMessage());
            return List.of("(audit log unavailable: " + e.getMessage() + ")");
        }
    }

    @Override
    public void close() {
    }

    private void ensureFileExists() {
        try {
            if (!Files.exists(logPath)) {
                Files.createFile(logPath);
            }
        } catch (IOException e) {
            fallbackLogger.severe("AdminKit: could not create audit log file: " + e.getMessage());
        }
    }

    private String formatLine(String actorName, String action, String target, String outcome, String detail) {
        return String.format(
                "%s | actor=%s | action=%s | target=%s | outcome=%s | detail=%s",
                Instant.now(),
                sanitize(actorName),
                sanitize(action),
                sanitize(target),
                sanitize(outcome),
                sanitize(detail)
        );
    }

    private void writeLine(String line) {
        try (BufferedWriter writer = Files.newBufferedWriter(logPath, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            writer.write(line);
            writer.newLine();
        } catch (IOException e) {
            fallbackLogger.severe("AdminKit AUDIT WRITE FAILURE: " + e.getMessage() + " | lost entry: " + line);
        }
    }

    private String sanitize(String input) {
        return input == null ? "null" : input.replaceAll("[\\r\\n\\t]", "_");
    }
}
