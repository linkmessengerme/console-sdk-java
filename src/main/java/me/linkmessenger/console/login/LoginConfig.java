package me.linkmessenger.console.login;

import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Trusted server configuration of a {@link LoginClient}: never take these values from an incoming token.
 * Immutable; create with {@link #builder()}.
 */
public final class LoginConfig {
    private final String issuer;
    private final String apiBaseUrl;
    private final List<String> clientIds;
    private final HttpClient httpClient;

    private LoginConfig(Builder b) {
        this.issuer = b.issuer;
        this.apiBaseUrl = b.apiBaseUrl;
        this.clientIds = List.copyOf(b.clientIds);
        this.httpClient = b.httpClient;
    }

    /**
     * Starts building a configuration.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the issuer.
     *
     * @return the exact issuer origin
     */
    public String getIssuer() {
        return issuer;
    }

    /**
     * Returns the API origin.
     *
     * @return the origin, or {@code null} to use the issuer
     */
    public String getApiBaseUrl() {
        return apiBaseUrl;
    }

    /**
     * Returns the allowed Login client ids.
     *
     * @return an unmodifiable list
     */
    public List<String> getClientIds() {
        return clientIds;
    }

    /**
     * Returns the custom HTTP client.
     *
     * @return the client, or {@code null}
     */
    public HttpClient getHttpClient() {
        return httpClient;
    }

    /** Builds {@link LoginConfig}. Not thread-safe. */
    public static final class Builder {
        private String issuer;
        private String apiBaseUrl;
        private final List<String> clientIds = new ArrayList<>();
        private HttpClient httpClient;

        Builder() {
        }

        /**
         * Sets the exact issuer from Link Console, for example {@code https://api-sdk.linkmessenger.me}, without a
         * trailing slash. Required.
         *
         * @param issuer the issuer origin
         * @return this builder
         */
        public Builder issuer(String issuer) {
            this.issuer = issuer;
            return this;
        }

        /**
         * Sets the regional API origin that serves discovery, JWKS and UserInfo. Defaults to the issuer.
         *
         * @param apiBaseUrl the origin, or {@code null}
         * @return this builder
         */
        public Builder apiBaseUrl(String apiBaseUrl) {
            this.apiBaseUrl = apiBaseUrl;
            return this;
        }

        /**
         * Sets this backend's Login client ids (1 to 32, each 1-40 characters). Required.
         *
         * @param clientIds the public Login client ids of your iOS, Android and Web apps
         * @return this builder
         */
        public Builder clientIds(List<String> clientIds) {
            this.clientIds.clear();
            if (clientIds != null) {
                this.clientIds.addAll(clientIds);
            }
            return this;
        }

        /**
         * Sets this backend's Login client ids.
         *
         * @param clientIds the public Login client ids
         * @return this builder
         */
        public Builder clientIds(String... clientIds) {
            return clientIds(clientIds == null ? null : Arrays.asList(clientIds));
        }

        /**
         * Uses a custom {@link HttpClient}. The SDK follows no redirects, sends no cookies and caps each request
         * at five seconds.
         *
         * @param httpClient the client, or {@code null}
         * @return this builder
         */
        public Builder httpClient(HttpClient httpClient) {
            this.httpClient = httpClient;
            return this;
        }

        /**
         * Builds the configuration. It is validated by {@link LoginClient#create(LoginConfig)}.
         *
         * @return the configuration
         * @throws InvalidLoginConfigException when a client id is {@code null}
         */
        public LoginConfig build() {
            if (clientIds.contains(null)) {
                throw new InvalidLoginConfigException();
            }
            return new LoginConfig(this);
        }
    }
}
