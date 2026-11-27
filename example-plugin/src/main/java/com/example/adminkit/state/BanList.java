package com.example.adminkit.state;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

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

    private void load() {
        try {
            if (!Files.exists(storePath)) {
                Files.createFile(storePath);
                return;
            }
            for (String line : Files.readAllLines(storePath)) {
                parseLine(line).ifPresent(entry -> bans.put(entry.username().toLowerCase(), entry));
            }
        } catch (IOException e) {
            fallbackLogger.severe("AdminKit: failed to load ban list: " + e.getMessage());
        }
    }

    private Optional<Entry> parseLine(String line) {
        if (line.isBlank()) {
            return Optional.empty();
        }
        String[] parts = line.split("\t", 3);
        if (parts.length != 3) {
            fallbackLogger.warning("AdminKit: skipping malformed ban-list line: " + line);
            return Optional.empty();
        }
        try {
            return Optional.of(new Entry(parts[0], Instant.parse(parts[1]), parts[2]));
        } catch (DateTimeParseException e) {
            fallbackLogger.warning("AdminKit: skipping ban-list line with invalid timestamp: " + line);
            return Optional.empty();
        }
    }

    private void persist() {
        StringBuilder sb = new StringBuilder();
        for (Entry entry : bans.values()) {
            sb.append(entry.username()).append('\t')
                    .append(entry.bannedAt()).append('\t')
                    .append(entry.reason()).append('\n');
        }
        try {
            Files.writeString(storePath, sb.toString(), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            fallbackLogger.severe("AdminKit: failed to persist ban list: " + e.getMessage());
        }
    }
}
