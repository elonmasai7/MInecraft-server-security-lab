package com.example.adminkit.audit;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;

/**
 * AuditLogger
 * ----------------------------------------------------------------------
 * Append-only, timestamped audit trail for privileged actions.
 *
 * Why this exists as its own class instead of just calling
 * Bukkit's getLogger().info(...):
 *
 *  - It writes to a dedicated file under the plugin's data folder, so it
 *    survives server log rotation/truncation policies that aren't aware
 *    of security requirements.
 *  - Every line is self-contained (timestamp, actor, action, target,
 *    outcome) so entries can be grepped/parsed by an external SIEM
 *    without needing to reconstruct context from surrounding lines.
 *  - Writes are flushed and appended synchronously. For a real
 *    production deployment at high volume you'd want a buffered async
 *    writer with a bounded queue — but synchronous-and-simple is the
 *    right default for a security control: silently losing audit
 *    records to a buffering optimization is worse than a small
 *    throughput cost.
 */
public final class AuditLogger implements AutoCloseable {

    private final Path logPath;
    private final Logger fallbackLogger;

    public AuditLogger(Path logPath, Logger fallbackLogger) {
        this.logPath = logPath;
        this.fallbackLogger = fallbackLogger;
        ensureFileExists();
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

    /**
     * Logs a privileged action attempt, successful or not.
     *
     * @param actorName   the command sender's name (never trust this alone
     *                    for identity in a high-security context — pair
     *                    with UUID where available)
     * @param action      short machine-readable action tag, e.g. "GRANT", "KICK"
     * @param target      the entity/player the action was directed at, or "-"
     * @param outcome     "ALLOWED", "DENIED_PERMISSION", "DENIED_VALIDATION",
     *                    "DENIED_RATE_LIMIT", or "ERROR"
     * @param detail      free-text detail, already validated/sanitized by
     *                    the caller — this method does not re-validate,
     *                    it only escapes newlines to keep one log entry
     *                    per line.
     */
    public synchronized void logAction(String actorName, String action, String target,
                                        String outcome, String detail) {
        String line = String.format(
                "%s | actor=%s | action=%s | target=%s | outcome=%s | detail=%s",
                Instant.now(),
                sanitizeForLogLine(actorName),
                sanitizeForLogLine(action),
                sanitizeForLogLine(target),
                sanitizeForLogLine(outcome),
                sanitizeForLogLine(detail)
        );
        writeLine(line);
    }

    public synchronized void logSystemEvent(String message) {
        String line = String.format("%s | SYSTEM | %s", Instant.now(), sanitizeForLogLine(message));
        writeLine(line);
    }

    /**
     * Reads the last N lines of the audit log for in-game display via
     * /akauditlog. This is read-only and does not interpret log content
     * as anything other than plain text to display back to an already
     * permission-checked viewer.
     */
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

    private void writeLine(String line) {
        try (BufferedWriter writer = Files.newBufferedWriter(
                logPath, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            writer.write(line);
            writer.newLine();
        } catch (IOException e) {
            // Audit logging failure is itself a security-relevant event.
            // We fall back to the plugin/server logger so it isn't silently
            // swallowed, rather than letting a disk/permission issue
            // suppress all record of privileged actions.
            fallbackLogger.severe("AdminKit AUDIT WRITE FAILURE: " + e.getMessage()
                    + " | lost entry: " + line);
        }
    }

    /**
     * Strips newlines/control characters so a crafted argument can't be
     * used to inject fake log lines (log injection is a real, simple
     * bug class: if you let an attacker put "\n2024-01-01 | outcome=ALLOWED"
     * into a field you log verbatim, they can forge audit history).
     */
    private String sanitizeForLogLine(String input) {
        if (input == null) {
            return "null";
        }
        return input.replaceAll("[\\r\\n\\t]", "_");
    }

    @Override
    public void close() {
        // No persistent resources held open between writes (each write
        // opens/closes its own handle), so nothing to release here today.
        // Method kept for AutoCloseable symmetry / future buffered writer.
    }
}
