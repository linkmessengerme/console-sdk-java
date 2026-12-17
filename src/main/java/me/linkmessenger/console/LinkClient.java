package me.linkmessenger.console;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import me.linkmessenger.console.internal.Credentials;
import me.linkmessenger.console.internal.Idempotency;
import me.linkmessenger.console.internal.Sleeper;
import me.linkmessenger.console.internal.TokenSource;
import me.linkmessenger.console.internal.Transport;
import me.linkmessenger.console.internal.UserInfoTransport;
import me.linkmessenger.console.login.LoginService;
import me.linkmessenger.console.miniapps.MiniAppsService;
import me.linkmessenger.console.otp.OtpService;
import me.linkmessenger.console.payments.PaymentsService;
import me.linkmessenger.console.receipts.ReceiptsService;

/**
 * The Link Console server client.
 *
 * <p>Create one per OAuth client and reuse it: it is thread-safe and caches one app access token per scope
 * ({@code otp}, {@code payments}, {@code receipts}), each minted lazily on first use. The client holds no
 * resources that need closing.
 *
 * <pre>{@code
 * LinkClient client = LinkClient.fromFile(Path.of("link-oauth-client.json"));
 * SendOtpResponse sent = client.otp().send(SendOtpRequest.builder()
 *     .phone("+85251234567")
 *     .code("123456")
 *     .build());
 * }</pre>
 */
public final class LinkClient {
    /** The SDK version, sent in the User-Agent. */
    public static final String VERSION = "0.5.0";

    static final String SCOPE_OTP = "otp";
    static final String SCOPE_PAYMENTS = "payments";
    static final String SCOPE_RECEIPTS = "receipts";

    private final Credentials credentials;
    private final OtpService otp;
    private final LoginService login;
    private final MiniAppsService miniApps;
    private final PaymentsService payments;
    private final ReceiptsService receipts;

    private LinkClient(Credentials credentials, ClientOptions options) {
        this.credentials = credentials;
        Duration timeout = options.getTimeout();
        HttpClient http = options.getHttpClient();
        if (http == null) {
            HttpClient.Builder builder = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER);
            if (!timeout.isZero()) {
                builder.connectTimeout(timeout);
            }
            http = builder.build();
        }
        String userAgent = "link-console-sdk-java/" + VERSION;
        if (!options.getUserAgentSuffix().isEmpty()) {
            userAgent += " " + options.getUserAgentSuffix();
        }
        Duration deadline = timeout.isZero() ? null : timeout;
        this.otp = new OtpService(transport(http, options, userAgent, deadline, SCOPE_OTP));
        this.payments = new PaymentsService(transport(http, options, userAgent, deadline, SCOPE_PAYMENTS));
        this.receipts = new ReceiptsService(transport(http, options, userAgent, deadline, SCOPE_RECEIPTS));
        UserInfoTransport userInfo = new UserInfoTransport(credentials.apiBaseUrl(), http, userAgent,
            deadline == null ? ClientOptions.DEFAULT_TIMEOUT : deadline);
        this.login = new LoginService(userInfo);
        this.miniApps = new MiniAppsService(userInfo);
    }

    private Transport transport(HttpClient http, ClientOptions options, String userAgent, Duration deadline,
            String scope) {
        Clock clock = options.clock();
        TokenSource tokens = new TokenSource(http, java.net.URI.create(credentials.tokenUrl()),
            credentials.clientId(), credentials.issuer(), credentials.privateKey(), scope, userAgent, clock, deadline);
        return new Transport(http, credentials.apiBaseUrl(), tokens, userAgent, options.getRetry(), deadline,
            options.sleeper());
    }

    /**
     * Creates a client from a key-file downloaded from Link Console.
     *
     * @param path the {@code link_oauth_client} JSON key-file
     * @return the client
     * @throws ConfigException when the file cannot be read or is invalid
     */
    public static LinkClient fromFile(Path path) {
        return fromFile(path, ClientOptions.defaults());
    }

    /**
     * Creates a client from a key-file with options.
     *
     * @param path the {@code link_oauth_client} JSON key-file
     * @param options the options
     * @return the client
     * @throws ConfigException when the file cannot be read or is invalid
     */
    public static LinkClient fromFile(Path path, ClientOptions options) {
        return fromCredentials(Credentials.loadFile(path), options);
    }

    /**
     * Creates a client from the key-file contents.
     *
     * @param json the {@code link_oauth_client} JSON
     * @return the client
     * @throws ConfigException when the JSON is invalid
     */
    public static LinkClient fromJson(String json) {
        return fromJson(json, ClientOptions.defaults());
    }

    /**
     * Creates a client from the key-file contents with options.
     *
     * @param json the {@code link_oauth_client} JSON
     * @param options the options
     * @return the client
     * @throws ConfigException when the JSON is invalid
     */
    public static LinkClient fromJson(String json, ClientOptions options) {
        if (json == null) {
            throw new ConfigException("credentials JSON is required");
        }
        return fromCredentials(Credentials.loadJson(json.getBytes(StandardCharsets.UTF_8)), options);
    }

    private static LinkClient fromCredentials(Credentials credentials, ClientOptions options) {
        ClientOptions opts = options == null ? ClientOptions.defaults() : options;
        Credentials creds = credentials;
        if (opts.getBaseUrl() != null) {
            creds = creds.withBaseUrl(opts.getBaseUrl());
        }
        return new LinkClient(creds, opts);
    }

    /**
     * Starts building a client without a key-file. The token URL and issuer are derived from the base URL.
     * Prefer {@link #fromFile(Path)}.
     *
     * @param clientId the OAuth client id ({@code client_id} of the key-file)
     * @param privateKeyPem the PEM PKCS#8 Ed25519 private key ({@code private_key})
     * @param baseUrl the API base URL ({@code api_base_url})
     * @return a builder
     */
    public static Builder builder(String clientId, String privateKeyPem, String baseUrl) {
        return new Builder(clientId, privateKeyPem, baseUrl);
    }

    /**
     * Generates a random idempotency key (UUIDv4 from a cryptographic RNG).
     *
     * @return a new key
     */
    public static String newIdempotencyKey() {
        return Idempotency.newKey();
    }

    /**
     * Returns the OTP service (scope {@code otp}).
     *
     * @return the service
     */
    public OtpService otp() {
        return otp;
    }

    /**
     * Returns Login UserInfo, which uses a caller-supplied user access token.
     *
     * @return the service
     */
    public LoginService login() {
        return login;
    }

    /**
     * Returns Mini Apps UserInfo, which uses a caller-supplied {@code ma_} token.
     *
     * @return the service
     */
    public MiniAppsService miniApps() {
        return miniApps;
    }

    /**
     * Returns Mini Apps merchant payments (scope {@code payments}).
     *
     * @return the service
     */
    public PaymentsService payments() {
        return payments;
    }

    /**
     * Returns online receipts (scope {@code receipts}).
     *
     * @return the service
     */
    public ReceiptsService receipts() {
        return receipts;
    }

    /**
     * Returns non-secret facts about the credentials.
     *
     * @return type, client id, project id, environment and API base URL
     */
    public CredentialsInfo credentialsInfo() {
        return new CredentialsInfo(credentials.type(), credentials.clientId(), credentials.projectId(),
            credentials.environment(), credentials.apiBaseUrl());
    }

    @Override
    public String toString() {
        return "LinkClient{clientId=" + credentials.clientId() + ", apiBaseUrl=" + credentials.apiBaseUrl() + "}";
    }

    /** Builds a {@link LinkClient} from a client id, private key and base URL. Not thread-safe. */
    public static final class Builder {
        private final String clientId;
        private final String privateKeyPem;
        private final String baseUrl;
        private final ClientOptions.Builder options = ClientOptions.builder();

        Builder(String clientId, String privateKeyPem, String baseUrl) {
            this.clientId = clientId;
            this.privateKeyPem = privateKeyPem;
            this.baseUrl = baseUrl;
        }

        /**
         * Uses a custom {@link HttpClient}; see {@link ClientOptions.Builder#httpClient(HttpClient)}.
         *
         * @param httpClient the client
         * @return this builder
         */
        public Builder httpClient(HttpClient httpClient) {
            options.httpClient(httpClient);
            return this;
        }

        /**
         * Sets the per-request deadline; see {@link ClientOptions.Builder#timeout(Duration)}.
         *
         * @param timeout the timeout; {@link Duration#ZERO} disables it
         * @return this builder
         */
        public Builder timeout(Duration timeout) {
            options.timeout(timeout);
            return this;
        }

        /**
         * Sets the retry policy.
         *
         * @param retry the policy
         * @return this builder
         */
        public Builder retry(RetryConfig retry) {
            options.retry(retry);
            return this;
        }

        /**
         * Disables retries.
         *
         * @return this builder
         */
        public Builder noRetries() {
            options.noRetries();
            return this;
        }

        /**
         * Appends a product token to the User-Agent; see {@link ClientOptions.Builder#userAgentSuffix(String)}.
         *
         * @param suffix the suffix
         * @return this builder
         * @throws ConfigException when the suffix contains CR, LF, another control character or non-ASCII
         */
        public Builder userAgentSuffix(String suffix) {
            options.userAgentSuffix(suffix);
            return this;
        }

        Builder clock(Clock clock) {
            options.clock(clock);
            return this;
        }

        Builder sleeper(Sleeper sleeper) {
            options.sleeper(sleeper);
            return this;
        }

        /**
         * Builds the client.
         *
         * @return the client
         * @throws ConfigException when the client id, key or base URL is invalid
         */
        public LinkClient build() {
            ClientOptions opts = options.baseUrl(baseUrl).build();
            if (opts.getBaseUrl() == null) {
                throw new ConfigException("base URL is required; use LinkClient.fromFile or pass a base URL");
            }
            return new LinkClient(Credentials.fromClientKey(clientId, privateKeyPem, opts.getBaseUrl()), opts);
        }
    }
}
