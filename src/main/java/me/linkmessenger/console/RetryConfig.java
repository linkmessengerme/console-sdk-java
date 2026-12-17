package me.linkmessenger.console;

import java.time.Duration;

/**
 * Retry policy for transient failures (connection errors, HTTP 408, 429, 500, 502, 503, 504 and an
 * in-progress idempotent request). Only calls with an idempotency key or a body-level operation id are retried,
 * always with the same key and an identical body.
 *
 * <p>The delay before retry {@code n} is {@code d = min(initialBackoff * 2^(n-1), maxBackoff)}, randomized to
 * {@code [d/2, d)}.
 *
 * @param maxRetries retries after the first attempt; {@code 0} or less disables retries
 * @param initialBackoff the first delay; {@code null} or non-positive means 100 ms
 * @param maxBackoff the delay cap; {@code null} or non-positive means 2 s
 */
public record RetryConfig(int maxRetries, Duration initialBackoff, Duration maxBackoff) {
    private static final Duration DEFAULT_INITIAL = Duration.ofMillis(100);
    private static final Duration DEFAULT_MAX = Duration.ofSeconds(2);

    /**
     * Normalizes the values.
     *
     * @param maxRetries retries after the first attempt
     * @param initialBackoff the first delay
     * @param maxBackoff the delay cap
     */
    public RetryConfig {
        if (maxRetries < 0) {
            maxRetries = 0;
        }
        if (initialBackoff == null || initialBackoff.isNegative() || initialBackoff.isZero()) {
            initialBackoff = DEFAULT_INITIAL;
        }
        if (maxBackoff == null || maxBackoff.isNegative() || maxBackoff.isZero()) {
            maxBackoff = DEFAULT_MAX;
        }
    }

    /**
     * Returns the default policy: 2 retries, 100 ms initial backoff, 2 s maximum backoff.
     *
     * @return the default policy
     */
    public static RetryConfig defaults() {
        return new RetryConfig(2, DEFAULT_INITIAL, DEFAULT_MAX);
    }

    /**
     * Returns a policy without retries.
     *
     * @return a policy with {@code maxRetries == 0}
     */
    public static RetryConfig none() {
        return new RetryConfig(0, DEFAULT_INITIAL, DEFAULT_MAX);
    }
}
