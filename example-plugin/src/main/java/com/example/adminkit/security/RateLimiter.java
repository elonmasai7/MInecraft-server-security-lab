package com.example.adminkit.security;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * RateLimiter
 * ----------------------------------------------------------------------
 * A simple sliding-window rate limiter, keyed per actor (player/console
 * name), shared across all of AdminKit's privileged commands.
 *
 * This exists to blunt two realistic abuse scenarios even from an
 * *authorized* but compromised account:
 *   - A compromised operator account being used to rapidly kick/grant
 *     at machine speed (a strong signal of automated abuse rather than
 *     a human administrator).
 *   - Accidental or malicious command-spam that would otherwise flood
 *     the audit log and make genuine incidents harder to find.
 *
 * It is intentionally simple (in-memory, not distributed) — fine for a
 * single server process, which is the deployment model here.
 */
public final class RateLimiter {

    private final int maxActions;
    private final long windowMillis;
    private final Map<String, ConcurrentLinkedDeque<Long>> history = new ConcurrentHashMap<>();

    public RateLimiter(int maxActions, int windowSeconds) {
        this.maxActions = maxActions;
        this.windowMillis = windowSeconds * 1000L;
    }

    /**
     * Returns true if the actor is still within their allowed action
     * budget, and records this attempt. Returns false (and does NOT
     * consume budget) if the actor is currently rate-limited.
     */
    public boolean tryAcquire(String actorKey) {
        long now = System.currentTimeMillis();
        ConcurrentLinkedDeque<Long> timestamps =
                history.computeIfAbsent(actorKey, k -> new ConcurrentLinkedDeque<>());

        synchronized (timestamps) {
            // Evict timestamps outside the sliding window.
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > windowMillis) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxActions) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }
}
