package me.linkmessenger.console;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import me.linkmessenger.console.internal.Http;
import me.linkmessenger.console.internal.Sleeper;

/**
 * Options for {@link LinkClient#fromFile(java.nio.file.Path, ClientOptions)} and
 * {@link LinkClient#fromJson(String, ClientOptions)}. Immutable; create with {@link #builder()}.
 */
public final class ClientOptions {
    /** The default per-request deadline. */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

    private final String baseUrl;
    private final HttpClient httpClient;
    private final Duration timeout;
    private final RetryConfig retry;
    private final String userAgentSuffix;
    private final Clock clock;
    private final Sleeper sleeper;

    private ClientOptions(Builder b) {
        this.baseUrl = b.baseUrl;
        this.httpClient = b.httpClient;
        this.timeout = b.timeout;
        this.retry = b.retry;
        this.userAgentSuffix = b.userAgentSuffix;
        this.clock = b.clock;
        this.sleeper = b.sleeper;
    }

    /**
     * Returns the default options.
     *
     * @return options with a 10 s timeout and the default retry policy
     */
    public static ClientOptions defaults() {
        return builder().build();
    }

    /**
     * Starts building options.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the base URL override.
     *
     * @return the base URL without trailing slash, or {@code null} to use the key-file {@code api_base_url}
     */
    public String getBaseUrl() {
        return baseUrl;
    }

    /**
     * Returns the custom HTTP client.
     *
     * @return the client, or {@code null} for an SDK-owned client
     */
    public HttpClient getHttpClient() {
        return httpClient;
    }

    /**
     * Returns the per-request deadline.
     *
     * @return the timeout; {@link Duration#ZERO} means no deadline
     */
    public Duration getTimeout() {
        return timeout;
    }

    /**
     * Returns the retry policy.
     *
     * @return the policy
     */
    public RetryConfig getRetry() {
        return retry;
    }

    /**
     * Returns the User-Agent suffix.
     *
     * @return the suffix, empty for none
     */
    public String getUserAgentSuffix() {
        return userAgentSuffix;
    }

    Clock clock() {
        return clock;
    }

    Sleeper sleeper() {
        return sleeper;
    }

    /** Builds {@link ClientOptions}. Not thread-safe. */
    public static final class Builder {
        private String baseUrl;
        private HttpClient httpClient;
        private Duration timeout = DEFAULT_TIMEOUT;
        private RetryConfig retry = RetryConfig.defaults();
        private String userAgentSuffix = "";
        private Clock clock = Clock.systemUTC();
        private Sleeper sleeper = Sleeper.SYSTEM;

        Builder() {
        }

        /**
         * Overrides where requests go: replaces {@code api_base_url} and sets the token URL to
         * {@code baseUrl + "/oauth/v1/token"}. The key-file issuer (the assertion audience) is kept.
         *
         * @param baseUrl the base URL, or {@code null} to clear the override
         * @return this builder
         */
        public Builder baseUrl(String baseUrl) {
            String trimmed = baseUrl == null ? "" : stripTrailingSlashes(baseUrl.trim());
            this.baseUrl = trimmed.isEmpty() ? null : trimmed;
            return this;
        }

        /**
         * Uses a custom {@link HttpClient} (proxy, TLS, executor). The SDK still applies its own deadline. For
         * UserInfo and Login the SDK uses a copy that follows no redirects and sends no cookies.
         *
         * @param httpClient the client, or {@code null} for an SDK-owned client
         * @return this builder
         */
        public Builder httpClient(HttpClient httpClient) {
            this.httpClient = httpClient;
            return this;
        }

        /**
         * Sets the per-request deadline covering connect, send and the whole response body. Default 10 s.
         *
         * @param timeout the timeout; {@link Duration#ZERO} disables it
         * @return this builder
         * @throws ConfigException when negative
         */
        public Builder timeout(Duration timeout) {
            if (timeout != null && timeout.isNegative()) {
                throw new ConfigException("timeout must not be negative");
            }
            this.timeout = timeout == null ? DEFAULT_TIMEOUT : timeout;
            return this;
        }

        /**
         * Sets the retry policy.
         *
         * @param retry the policy; {@code null} restores the default
         * @return this builder
         */
        public Builder retry(RetryConfig retry) {
            this.retry = retry == null ? RetryConfig.defaults() : retry;
            return this;
        }

        /**
         * Disables retries.
         *
         * @return this builder
         */
        public Builder noRetries() {
            this.retry = RetryConfig.none();
            return this;
        }

        /**
         * Appends a product token to the User-Agent, for example {@code my-shop/2.1}. Surrounding whitespace is
         * removed; the rest must be printable ASCII ({@code 0x20}-{@code 0x7E}).
         *
         * @param suffix the suffix, or {@code null} for none
         * @return this builder
         * @throws ConfigException when the suffix contains CR, LF, another control character or non-ASCII
         */
        public Builder userAgentSuffix(String suffix) {
            String trimmed = suffix == null ? "" : suffix.trim();
            if (!Http.isPrintableAscii(trimmed)) {
                throw new ConfigException("user agent suffix must contain only printable ASCII characters");
            }
            this.userAgentSuffix = trimmed;
            return this;
        }

        Builder clock(Clock clock) {
            this.clock = clock;
            return this;
        }

        Builder sleeper(Sleeper sleeper) {
            this.sleeper = sleeper;
            return this;
        }

        /**
         * Builds the options.
         *
         * @return immutable options
         */
        public ClientOptions build() {
            return new ClientOptions(this);
        }

        private static String stripTrailingSlashes(String s) {
            int end = s.length();
            while (end > 0 && s.charAt(end - 1) == '/') {
                end--;
            }
            return s.substring(0, end);
        }
    }
}
