package me.linkmessenger.console.internal;

import java.time.Duration;

/** Waits between retries; replaceable in tests. */
@FunctionalInterface
public interface Sleeper {
    /** Sleeps with {@link java.util.concurrent.TimeUnit#sleep}. */
    Sleeper SYSTEM = d -> java.util.concurrent.TimeUnit.NANOSECONDS.sleep(Math.max(0, d.toNanos()));

    /**
     * Waits.
     *
     * @param duration how long
     * @throws InterruptedException when interrupted
     */
    void sleep(Duration duration) throws InterruptedException;
}
