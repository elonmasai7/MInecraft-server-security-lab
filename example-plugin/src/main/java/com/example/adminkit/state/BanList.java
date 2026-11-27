package com.example.adminkit.state;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * BanList
 * ----------------------------------------------------------------------
 * A tiny, file-backed ban store, separate from Bukkit's own built-in ban
 * list, used by AdminKit's /akban family of commands.
 *
 * This is NOT meant to replace vanilla/Bukkit banning for production use
 * — it exists so the ban-list *commands* have somewhere real to read and
 * write state, which is what makes them a useful teaching surface for
 * the same controls as GrantCommand/KickCommand (permission checks,
 * validation, audit logging), applied to a feature that persists state
 * across restarts rather than just acting on an online player.
 *
 * Storage format: one ban per line, `username<TAB>timestamp<TAB>reason`.
 * Kept deliberately simple and human-readable rather than serialized
 * binary/YAML, so an operator can `cat` the file during an incident
 * without tooling.
 */
public final class BanList {

    private final Path storePath;
    private final Logger fallbackLogger;
    private final Map<String, Entry> bans = new LinkedHashMap<>();

    public record Entry(String username, Instant bannedAt, String reason) {
    }

    public BanList(Path storePath, Logger fallbackLogger) {
        this.storePath = storePath;
        this.fallbackLogger = fallbackLogger;
        load();
    }

    private void load() {
        try {
            if (!Files.exists(storePath)) {
                Files.createFile(storePath);
                return;
            }
            for (String line : Files.readAllLines(storePath)) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split("\t", 3);
                if (parts.length != 3) {
                    fallbackLogger.warning("AdminKit: skipping malformed ban-list line: " + line);
                    continue;
                }
                bans.put(parts[0].toLowerCase(),
                        new Entry(parts[0], Instant.parse(parts[1]), parts[2]));
            }
        } catch (IOException | java.time.format.DateTimeParseException e) {
            fallbackLogger.severe("AdminKit: failed to load ban list: " + e.getMessage());
        }
    }

    /**
     * Adds (or overwrites) a ban entry and persists the full list.
     * Caller is responsible for having already validated username and
     * reason via InputValidator before this is called — this class does
     * not re-validate, it only stores what it's given. Keeping
     * validation at the command layer and persistence at this layer is
     * a deliberate separation so each class has one job.
     */
    public synchronized void addBan(String username, String reason) {
        bans.put(username.toLowerCase(), new Entry(username, Instant.now(), reason));
        persist();
    }

    public synchronized boolean removeBan(String username) {
        boolean removed = bans.remove(username.toLowerCase()) != null;
        if (removed) {
            persist();
        }
        return removed;
    }

    public synchronized Optional<Entry> get(String username) {
        return Optional.ofNullable(bans.get(username.toLowerCase()));
    }

    public synchronized boolean isBanned(String username) {
        return bans.containsKey(username.toLowerCase());
    }

    public synchronized Map<String, Entry> all() {
        return new LinkedHashMap<>(bans);
    }

    private void persist() {
        StringBuilder sb = new StringBuilder();
        for (Entry entry : bans.values()) {
            sb.append(entry.username()).append('\t')
                    .append(entry.bannedAt()).append('\t')
                    .append(entry.reason()).append('\n');
        }
        try {
            Files.writeString(storePath, sb.toString(),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            fallbackLogger.severe("AdminKit: failed to persist ban list: " + e.getMessage());
        }
    }
}
