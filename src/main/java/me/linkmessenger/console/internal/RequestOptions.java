package me.linkmessenger.console.internal;

/**
 * Per-call transport options.
 *
 * @param idempotencyKey the {@code Idempotency-Key} header, or {@code null}
 * @param retrySafe whether the call may be retried without a key (reads, body-level operation ids)
 */
public record RequestOptions(String idempotencyKey, boolean retrySafe) {
    /**
     * A call with an idempotency key.
     *
     * @param key the key
     * @return the options
     */
    public static RequestOptions withKey(String key) {
        return new RequestOptions(key, false);
    }

    /**
     * A retry-safe call without a key.
     *
     * @return the options
     */
    public static RequestOptions retrySafeCall() {
        return new RequestOptions(null, true);
    }

    /**
     * A call that is never retried.
     *
     * @return the options
     */
    public static RequestOptions once() {
        return new RequestOptions(null, false);
    }
}
