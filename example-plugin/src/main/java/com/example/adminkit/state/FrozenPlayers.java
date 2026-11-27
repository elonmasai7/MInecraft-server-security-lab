package com.example.adminkit.state;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FrozenPlayers
 * ----------------------------------------------------------------------
 * In-memory registry of currently frozen players, keyed by UUID (not
 * name) deliberately: names can be reused/changed, UUIDs are stable
 * identity. Any security-relevant state that needs to "mean the same
 * player" across a session should key on UUID, not display name — this
 * is a common, easy-to-miss bug source in homemade admin plugins.
 *
 * Intentionally in-memory only (not persisted across restarts): freezing
 * is meant as a short-term "hold a player in place while staff respond"
 * tool, not a punishment that should survive a server restart. If you
 * want persistence, that's a deliberate product decision to make
 * explicitly, not a side effect of how this class happens to be built.
 */
public final class FrozenPlayers {

    private final Set<UUID> frozen = ConcurrentHashMap.newKeySet();

    public void freeze(UUID playerId) {
        frozen.add(playerId);
    }

    public void unfreeze(UUID playerId) {
        frozen.remove(playerId);
    }

    public boolean isFrozen(UUID playerId) {
        return frozen.contains(playerId);
    }

    public Set<UUID> all() {
        return Collections.unmodifiableSet(frozen);
    }
}
