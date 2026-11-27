package com.example.adminkit.security;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

public final class RateLimiter {

    private final int maxActions;
    private final long windowMillis;
    private final Map<String, ConcurrentLinkedDeque<Long>> history = new ConcurrentHashMap<>();

    public RateLimiter(int maxActions, int windowSeconds) {
        this.maxActions = maxActions;
        this.windowMillis = windowSeconds * 1000L;
    }

    public boolean tryAcquire(String actorKey) {
        long now = System.currentTimeMillis();
        ConcurrentLinkedDeque<Long> timestamps = history.computeIfAbsent(actorKey, k -> new ConcurrentLinkedDeque<>());

        synchronized (timestamps) {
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
