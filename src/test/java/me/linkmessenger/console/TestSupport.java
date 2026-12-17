package me.linkmessenger.console;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Access to package-private client hooks for tests in other packages. */
public final class TestSupport {
    private TestSupport() {
    }

    /**
     * A client builder for a fake server: no retries and no sleeping between retries.
     *
     * @param keys the keys
     * @param baseUrl the base URL
     * @return the builder
     */
    public static LinkClient.Builder builder(TestKeys keys, String baseUrl) {
        return LinkClient.builder(TestKeys.CLIENT_ID, keys.privatePem(), baseUrl).noRetries().sleeper(d -> { });
    }

    /**
     * Uses a clock.
     *
     * @param builder the builder
     * @param clock the clock
     * @return the builder
     */
    public static LinkClient.Builder clock(LinkClient.Builder builder, Clock clock) {
        return builder.clock(clock);
    }

    /** A clock tests can move. */
    public static final class MutableClock extends Clock {
        private volatile Instant now;

        /**
         * Creates the clock.
         *
         * @param now the initial time
         */
        public MutableClock(Instant now) {
            this.now = now;
        }

        /**
         * Moves the clock.
         *
         * @param d the amount
         */
        public void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
