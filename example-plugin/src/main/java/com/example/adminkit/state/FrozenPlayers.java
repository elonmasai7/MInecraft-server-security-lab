package com.example.adminkit.state;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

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
