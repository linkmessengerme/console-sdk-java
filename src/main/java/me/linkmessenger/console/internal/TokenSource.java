package me.linkmessenger.console.internal;

import java.math.BigInteger;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.AuthenticationException;
import me.linkmessenger.console.ConnectionException;

/**
 * Mints app access tokens with the {@code client_credentials} grant and a {@code private_key_jwt} assertion,
 * and caches one token per scope. Thread-safe: one mint at a time.
 */
public final class TokenSource {
    private static final String CLIENT_ASSERTION_TYPE = "urn:ietf:params:oauth:client-assertion-type:jwt-bearer";
    private static final long ASSERTION_TTL_SECONDS = 300;
    private static final Duration EXPIRY_SKEW = Duration.ofSeconds(30);
    /** Upper bound of a cached token lifetime (ten years); larger {@code expires_in} values are saturated. */
    static final long MAX_EXPIRES_IN_SECONDS = 10L * 366 * 24 * 60 * 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final HttpClient http;
    private final URI tokenUrl;
    private final String clientId;
    private final String issuer;
    private final PrivateKey key;
    private final String scope;
    private final String userAgent;
    private final Clock clock;
    private final Duration timeout;

    private String token;
    private Instant expiry = Instant.MIN;

    /**
     * Creates a token source.
     *
     * @param http the HTTP client
     * @param tokenUrl the token endpoint
     * @param clientId the OAuth client id
     * @param issuer the assertion audience
     * @param key the Ed25519 private key
     * @param scope the requested scope
     * @param userAgent the User-Agent header
     * @param clock the clock
     * @param timeout the request deadline, or {@code null} for none
     */
    public TokenSource(HttpClient http, URI tokenUrl, String clientId, String issuer, PrivateKey key, String scope,
            String userAgent, Clock clock, Duration timeout) {
        this.http = http;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.issuer = issuer;
        this.key = key;
        this.scope = scope;
        this.userAgent = userAgent;
        this.clock = clock;
        this.timeout = timeout;
    }

    /**
     * Returns the cached token, minting a new one when it is missing or near expiry.
     *
     * @return the access token
     */
    public synchronized String token() {
        Instant now = clock.instant();
        if (token != null && now.isBefore(expiry)) {
            return token;
        }
        return refresh(now);
    }

    /** Drops the cached token, so the next call mints a new one. */
    public synchronized void invalidate() {
        token = null;
        expiry = Instant.MIN;
    }

    private String refresh(Instant now) {
        String assertion;
        try {
            assertion = buildAssertion(now);
        } catch (GeneralSecurityException e) {
            throw new ConnectionException("sign client assertion", e);
        }
        Map<String, String> form = new LinkedHashMap<>();
        form.put("client_assertion", assertion);
        form.put("client_assertion_type", CLIENT_ASSERTION_TYPE);
        form.put("client_id", clientId);
        form.put("grant_type", "client_credentials");
        if (scope != null && !scope.isEmpty()) {
            form.put("scope", scope);
        }
        StringBuilder body = new StringBuilder();
        for (Map.Entry<String, String> entry : form.entrySet()) {
            if (body.length() > 0) {
                body.append('&');
            }
            body.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)).append('=')
                .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(tokenUrl)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .build();
        } catch (IllegalArgumentException e) {
            throw Http.invalidRequest("token request failed");
        }
        HttpResponse<byte[]> response = Http.send(http, request, Http.MAX_BODY, false, timeout,
            "token request failed", true);

        Map<?, ?> tr = Map.of();
        try {
            Object tree = response.body().length == 0 ? null : Json.parse(response.body());
            if (tree instanceof Map) {
                tr = (Map<?, ?>) tree;
            }
        } catch (JsonException e) {
            tr = Map.of();
        }
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw tokenError(status, tr, response.headers().firstValue("X-Request-Id").orElse(null),
                response.body());
        }
        String accessToken = string(tr, "access_token");
        if (accessToken.isEmpty()) {
            throw new AuthenticationException(status, null, "token endpoint returned no access_token", null, null,
                null);
        }
        if (!isValidAccessToken(accessToken)) {
            // Never echo the token or keep the body that holds it.
            throw new AuthenticationException(status, null, "token endpoint returned an invalid access_token", null,
                response.headers().firstValue("X-Request-Id").orElse(null), null);
        }
        Duration ttl = Duration.ofSeconds(expiresInSeconds(tr.get("expires_in")));
        expiry = ttl.compareTo(EXPIRY_SKEW) <= 0 ? now.plus(ttl) : now.plus(ttl).minus(EXPIRY_SKEW);
        token = accessToken;
        return token;
    }

    /**
     * Reads {@code expires_in} saturated to {@code [0, MAX_EXPIRES_IN_SECONDS]}, so a huge or negative value never
     * overflows the expiry; a value that is not an integer counts as 0.
     *
     * @param value the decoded JSON value
     * @return the lifetime in seconds
     */
    static long expiresInSeconds(Object value) {
        if (value instanceof Long) {
            return Math.max(0, Math.min((Long) value, MAX_EXPIRES_IN_SECONDS));
        }
        if (value instanceof BigInteger) {
            return ((BigInteger) value).signum() < 0 ? 0 : MAX_EXPIRES_IN_SECONDS;
        }
        return 0;
    }

    /**
     * Whether an access token can be sent as {@code Authorization: Bearer <token>}: one or more visible ASCII
     * characters ({@code 0x21}-{@code 0x7E}), so no whitespace, CR, LF or other control characters.
     *
     * @param token the token
     * @return whether it is valid
     */
    static boolean isValidAccessToken(String token) {
        if (token.isEmpty()) {
            return false;
        }
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c <= 0x20 || c > 0x7E) {
                return false;
            }
        }
        return true;
    }

    private static ApiException tokenError(int status, Map<?, ?> tr, String requestId, byte[] body) {
        String error = string(tr, "error");
        String message = string(tr, "error_description");
        if (message.isEmpty()) {
            message = error;
        }
        if (message.isEmpty()) {
            message = StatusText.of(status);
        }
        String code = error.toUpperCase(Locale.ROOT);
        if (status >= 500 || status == 408 || status == 429) {
            return new ApiException(status, code, message, null, requestId, body);
        }
        return new AuthenticationException(status, code, message, null, requestId, body);
    }

    private static String string(Map<?, ?> m, String key) {
        Object value = m.get(key);
        return value instanceof String ? (String) value : "";
    }

    private String buildAssertion(Instant now) throws GeneralSecurityException {
        byte[] jti = new byte[16];
        RANDOM.nextBytes(jti);
        long iat = now.getEpochSecond();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("aud", issuer);
        claims.put("exp", iat + ASSERTION_TTL_SECONDS);
        claims.put("iat", iat);
        claims.put("iss", clientId);
        claims.put("jti", Base64Url.encode(jti));
        claims.put("sub", clientId);
        return Ed25519.signJwt(key, claims);
    }
}
