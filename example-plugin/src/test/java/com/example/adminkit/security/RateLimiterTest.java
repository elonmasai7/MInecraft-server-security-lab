package com.example.adminkit.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for RateLimiter's sliding-window behavior.
 *
 * Covers the three properties that matter for its use as a security
 * control: (1) it actually caps throughput per actor, (2) actors don't
 * interfere with each other's budgets, and (3) the window actually
 * slides rather than permanently locking an actor out after they hit
 * the limit once.
 */
class RateLimiterTest {

    @Test
    void allowsActionsUpToTheLimit() {
        RateLimiter limiter = new RateLimiter(3, 60);
        assertTrue(limiter.tryAcquire("alice"));
        assertTrue(limiter.tryAcquire("alice"));
        assertTrue(limiter.tryAcquire("alice"));
    }

    @Test
    void blocksActionsOnceLimitIsExceeded() {
        RateLimiter limiter = new RateLimiter(2, 60);
        assertTrue(limiter.tryAcquire("bob"));
        assertTrue(limiter.tryAcquire("bob"));
        // Third request within the window should be denied.
        assertFalse(limiter.tryAcquire("bob"));
    }

    @Test
    void deniedAttemptsDoNotConsumeBudget() {
        RateLimiter limiter = new RateLimiter(1, 60);
        assertTrue(limiter.tryAcquire("carol"));
        // Repeatedly hitting the limiter while over budget should keep
        // returning false, not eventually flip true due to a bookkeeping
        // bug that consumes budget on denied attempts too.
        assertFalse(limiter.tryAcquire("carol"));
        assertFalse(limiter.tryAcquire("carol"));
        assertFalse(limiter.tryAcquire("carol"));
    }

    @Test
    void actorsHaveIndependentBudgets() {
        RateLimiter limiter = new RateLimiter(1, 60);
        assertTrue(limiter.tryAcquire("dave"));
        // dave is now at budget, but eve should be unaffected.
        assertFalse(limiter.tryAcquire("dave"));
        assertTrue(limiter.tryAcquire("eve"));
    }

    @Test
    void windowSlidesAfterTimeElapses() throws InterruptedException {
        // A short window (1 second) lets this test actually observe the
        // sliding behavior without the suite taking minutes to run.
        RateLimiter limiter = new RateLimiter(1, 1);
        assertTrue(limiter.tryAcquire("frank"));
        assertFalse(limiter.tryAcquire("frank"));

        // Wait for the window to fully elapse.
        Thread.sleep(1100);

        assertTrue(limiter.tryAcquire("frank"),
                "expected budget to be available again once the window slides past the earlier timestamp");
    }
}
