package me.linkmessenger.console.internal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.AuthenticationException;
import me.linkmessenger.console.ConnectionException;
import me.linkmessenger.console.FakeServer;
import me.linkmessenger.console.FakeServer.Response;
import me.linkmessenger.console.IdempotencyException;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.RateLimitException;
import me.linkmessenger.console.RetryConfig;
import me.linkmessenger.console.TestKeys;
import me.linkmessenger.console.TestSupport.MutableClock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TransportTest {
    private static final String PATH = "/sdk/v1/otp/send";
    private final FakeServer server = new FakeServer();
    private final TestKeys keys = TestKeys.generate();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T00:00:00Z"));

    @AfterEach
    void close() {
        server.close();
    }

    private TokenSource tokens(String baseUrl) {
        return new TokenSource(HttpClient.newHttpClient(), URI.create(baseUrl + "/oauth/v1/token"), TestKeys.CLIENT_ID,
            "https://issuer.example.test", keys.pair().getPrivate(), "otp", "link-console-sdk-java/test", clock,
            Duration.ofSeconds(5));
    }

    private Transport transport(int maxRetries) {
        return transport(server.url(), maxRetries);
    }

    private Transport transport(String baseUrl, int maxRetries) {
        return new Transport(HttpClient.newHttpClient(), baseUrl, tokens(baseUrl), "link-console-sdk-java/test",
            new RetryConfig(maxRetries, Duration.ofNanos(1), Duration.ofNanos(1)), Duration.ofSeconds(5), d -> { });
    }

    @Test
    void mapsApiError() {
        server.token("test-token").on(PATH, r -> Response.json(401,
            "{\"error\":{\"code\":\"INVALID_TOKEN\",\"message\":\"invalid or expired access token\"}}"));
        AuthenticationException e = assertThrows(AuthenticationException.class,
            () -> transport(0).postJson(PATH, Map.of("ok", "true"), RequestOptions.withKey("idem-1")));
        assertEquals("INVALID_TOKEN", e.getCode());
        assertEquals("invalid or expired access token", e.getApiMessage());
        assertEquals(401, e.getStatusCode());
    }

    @Test
    void retriesRequestInProgress() {
        AtomicInteger calls = new AtomicInteger();
        server.token("test-token").on(PATH, r -> calls.incrementAndGet() == 1
            ? Response.json(409, "{\"error\":{\"code\":\"IDEMPOTENCY_KEY_CONFLICT\",\"message\":\"in progress\","
                + "\"details\":{\"reason\":\"request_in_progress\"}}}")
            : Response.json(200, "{\"ok\":true}"));
        Object out = transport(1).postJson(PATH, Map.of("ok", "true"), RequestOptions.withKey("idem-1"));
        assertEquals(2, calls.get());
        assertEquals(Boolean.TRUE, ((Map<?, ?>) out).get("ok"));
        List<FakeServer.Request> sent = server.requests(PATH);
        assertEquals("idem-1", sent.get(0).header("Idempotency-Key"));
        assertEquals("idem-1", sent.get(1).header("Idempotency-Key"));
        assertArrayEquals(sent.get(0).body(), sent.get(1).body());
    }

    @Test
    void idempotencyConflictWithoutInProgressIsNotRetried() {
        server.token("t").on(PATH, r -> Response.json(409,
            "{\"error\":{\"code\":\"IDEMPOTENCY_KEY_CONFLICT\",\"message\":\"different payload\"}}"));
        assertThrows(IdempotencyException.class,
            () -> transport(2).postJson(PATH, Map.of(), RequestOptions.withKey("idem-1")));
        assertEquals(1, server.requests(PATH).size());
    }

    @Test
    void mintsBearerWithSignedAssertion() throws Exception {
        server.token("test-token").on(PATH, r -> Response.json(200, "{\"ok\":true}"));
        transport(0).postJson(PATH, Map.of(), RequestOptions.once());
        FakeServer.Request product = server.requests(PATH).get(0);
        assertEquals("Bearer test-token", product.header("Authorization"));
        assertEquals("application/json", product.header("Content-Type"));
        assertEquals("application/json", product.header("Accept"));
        assertEquals("link-console-sdk-java/test", product.header("User-Agent"));
        assertNull(product.header("Idempotency-Key"));

        FakeServer.Request token = server.requests("/oauth/v1/token").get(0);
        assertEquals("application/x-www-form-urlencoded", token.header("Content-Type"));
        assertEquals("application/json", token.header("Accept"));
        assertEquals("link-console-sdk-java/test", token.header("User-Agent"));
        Map<String, String> form = token.form();
        assertEquals("client_credentials", form.get("grant_type"));
        assertEquals("urn:ietf:params:oauth:client-assertion-type:jwt-bearer", form.get("client_assertion_type"));
        assertEquals(TestKeys.CLIENT_ID, form.get("client_id"));
        assertEquals("otp", form.get("scope"));

        String[] parts = form.get("client_assertion").split("\\.");
        assertEquals("{\"alg\":\"EdDSA\",\"typ\":\"JWT\"}",
            new String(Base64Url.decode(parts[0]), StandardCharsets.UTF_8));
        assertTrue(Ed25519.verify(keys.pair().getPublic(),
            (parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII), Base64Url.decode(parts[2])));
        Map<?, ?> claims = (Map<?, ?>) Json.parse(Base64Url.decode(parts[1]));
        assertEquals(TestKeys.CLIENT_ID, claims.get("iss"));
        assertEquals(TestKeys.CLIENT_ID, claims.get("sub"));
        assertEquals("https://issuer.example.test", claims.get("aud"));
        assertEquals(clock.instant().getEpochSecond(), claims.get("iat"));
        assertEquals(clock.instant().getEpochSecond() + 300, claims.get("exp"));
        String jti = (String) claims.get("jti");
        assertEquals(16, Base64Url.decode(jti).length);
        assertEquals(22, jti.length());
    }

    @Test
    void reMintsOnceOn401() {
        AtomicInteger minted = new AtomicInteger();
        server.on("/oauth/v1/token", r -> Response.json(200,
            "{\"access_token\":\"token-" + minted.incrementAndGet() + "\",\"expires_in\":900}"));
        server.on(PATH, r -> "Bearer token-1".equals(r.header("Authorization"))
            ? Response.json(401, "{\"error\":{\"code\":\"INVALID_TOKEN\",\"message\":\"expired\"}}")
            : Response.json(200, "{\"ok\":true}"));
        Object out = transport(0).postJson(PATH, Map.of(), RequestOptions.once());
        assertEquals(Boolean.TRUE, ((Map<?, ?>) out).get("ok"));
        assertEquals(2, minted.get());
        assertEquals(2, server.requests(PATH).size());
    }

    @Test
    void doesNotResendWhenReMintReturnsTheSameToken() {
        server.token("same").on(PATH, r -> Response.json(401, "{\"error\":{\"code\":\"INVALID_TOKEN\"}}"));
        assertThrows(AuthenticationException.class, () -> transport(0).postJson(PATH, Map.of(), RequestOptions.once()));
        assertEquals(1, server.requests(PATH).size());
        assertEquals(2, server.requests("/oauth/v1/token").size());
    }

    @Test
    void cachesTokenUntilExpiryMinusSkew() {
        AtomicInteger minted = new AtomicInteger();
        server.on("/oauth/v1/token", r -> Response.json(200,
            "{\"access_token\":\"t" + minted.incrementAndGet() + "\",\"expires_in\":"
                + (minted.get() == 1 ? 60 : 10) + "}"));
        TokenSource tokens = tokens(server.url());
        assertEquals("t1", tokens.token());
        clock.advance(Duration.ofSeconds(29));
        assertEquals("t1", tokens.token());
        clock.advance(Duration.ofSeconds(2));
        assertEquals("t2", tokens.token());
        clock.advance(Duration.ofSeconds(9));
        assertEquals("t2", tokens.token());
        clock.advance(Duration.ofSeconds(2));
        assertEquals("t3", tokens.token());
    }

    @Test
    void hugeOrOddExpiresInIsSaturated() {
        for (String expiresIn : new String[] {"9223372036854775807", "92233720368547758070", "1e30",
            "315360000000"}) {
            AtomicInteger minted = new AtomicInteger();
            server.on("/oauth/v1/token", r -> Response.json(200,
                "{\"access_token\":\"t" + minted.incrementAndGet() + "\",\"expires_in\":" + expiresIn + "}"));
            TokenSource tokens = tokens(server.url());
            assertEquals("t1", tokens.token(), expiresIn);
            clock.advance(Duration.ofDays(3650));
            // Integers are capped at ten years; "1e30" is not an integer and counts as 0 (re-mint), like Go.
            assertEquals(expiresIn.equals("1e30") ? "t2" : "t1", tokens.token(), expiresIn);
        }
        for (String expiresIn : new String[] {"-9223372036854775808", "-92233720368547758070", "-5", "0", "1.5",
            "\"900\"", "null"}) {
            AtomicInteger minted = new AtomicInteger();
            server.on("/oauth/v1/token", r -> Response.json(200,
                "{\"access_token\":\"t" + minted.incrementAndGet() + "\",\"expires_in\":" + expiresIn + "}"));
            TokenSource tokens = tokens(server.url());
            assertEquals("t1", tokens.token(), expiresIn);
            assertEquals("t2", tokens.token(), expiresIn);
        }
        assertEquals(TokenSource.MAX_EXPIRES_IN_SECONDS, TokenSource.expiresInSeconds(Long.MAX_VALUE));
        assertEquals(0, TokenSource.expiresInSeconds(Long.MIN_VALUE));
        assertEquals(900, TokenSource.expiresInSeconds(900L));
    }

    @Test
    void invalidAccessTokenIsAuthenticationErrorWithoutTheToken() {
        server.on(PATH, r -> Response.json(200, "{}"));
        for (String token : new String[] {"t1\\nX", "t1\\r\\nX-Evil: 1", "t1 X", "t1\\tX", "t1\\u0000",
            "t1\\u007f", "t1\\u00e9", "t1\\u0100"}) {
            AtomicInteger minted = new AtomicInteger();
            server.on("/oauth/v1/token", r -> {
                minted.incrementAndGet();
                return Response.json(200, "{\"access_token\":\"" + token + "\",\"expires_in\":900}")
                    .header("X-Request-Id", "req-7");
            });
            Transport t = transport(0);
            AuthenticationException e = assertThrows(AuthenticationException.class,
                () -> t.postJson(PATH, Map.of(), RequestOptions.withKey("k")), token);
            assertEquals("token endpoint returned an invalid access_token", e.getApiMessage());
            assertFalse(e.getMessage().contains("t1"), e.getMessage());
            assertEquals(0, e.getBody().length);
            assertEquals("req-7", e.getRequestId());
            assertNull(e.getCause());
            // Nothing was sent with it and nothing was cached.
            assertThrows(AuthenticationException.class, () -> t.postJson(PATH, Map.of(), RequestOptions.once()));
            assertEquals(2, minted.get());
        }
        assertEquals(0, server.requests(PATH).size());
    }

    @Test
    void requestBuildFailuresNeverEchoHeaderValues() {
        server.token("secret-token").on(PATH, r -> Response.json(200, "{}"));
        String agent = "ua\r\nX-Evil: secret-agent";
        // ClientOptions rejects such a suffix; these internal constructors take it to reach the JDK check.
        URI tokenUrl = URI.create(server.url() + "/oauth/v1/token");
        TokenSource badTokens = new TokenSource(HttpClient.newHttpClient(), tokenUrl, TestKeys.CLIENT_ID,
            "https://issuer.example.test", keys.pair().getPrivate(), "otp", agent, clock, Duration.ofSeconds(5));
        ConnectionException tokenFailure = assertThrows(ConnectionException.class, badTokens::token);
        assertEquals("token request failed: invalid HTTP request", tokenFailure.getMessage());
        assertNull(tokenFailure.getCause());
        assertEquals(0, server.requests("/oauth/v1/token").size());

        TokenSource good = tokens(server.url());
        Transport product = new Transport(HttpClient.newHttpClient(), server.url(), good, agent, RetryConfig.none(),
            Duration.ofSeconds(5), d -> { });
        ConnectionException e = assertThrows(ConnectionException.class,
            () -> product.postJson(PATH, Map.of(), RequestOptions.once()));
        assertEquals("request failed: invalid HTTP request", e.getMessage());
        assertNull(e.getCause());
        assertFalse(e.getMessage().contains("secret"));
        assertEquals(0, server.requests(PATH).size());
    }

    @Test
    void tokenEndpointErrors() {
        server.on("/oauth/v1/token", r -> Response.json(400,
            "{\"error\":\"invalid_client\",\"error_description\":\"unknown key\"}").header("X-Request-Id", "req-1"));
        AuthenticationException auth = assertThrows(AuthenticationException.class, () -> tokens(server.url()).token());
        assertEquals("INVALID_CLIENT", auth.getCode());
        assertEquals("unknown key", auth.getApiMessage());
        assertEquals("req-1", auth.getRequestId());

        server.on("/oauth/v1/token", r -> Response.json(200, "{\"token_type\":\"Bearer\"}"));
        AuthenticationException none = assertThrows(AuthenticationException.class, () -> tokens(server.url()).token());
        assertEquals("token endpoint returned no access_token", none.getApiMessage());

        AtomicInteger calls = new AtomicInteger();
        server.on("/oauth/v1/token", r -> calls.incrementAndGet() == 1
            ? Response.json(503, "{\"error\":\"temporarily_unavailable\"}")
            : Response.json(200, "{\"access_token\":\"ok\",\"expires_in\":900}"));
        server.on(PATH, r -> Response.json(200, "{}"));
        transport(1).postJson(PATH, Map.of(), RequestOptions.withKey("k"));
        assertEquals(2, calls.get());
    }

    @Test
    void retriesOnlyKeyedOrRetrySafeCalls() {
        server.token("t").on(PATH, r -> Response.json(503, "{\"code\":\"ERROR_CODE_UNAVAILABLE\"}"));
        assertThrows(ApiException.class, () -> transport(2).postJson(PATH, Map.of(), RequestOptions.once()));
        assertEquals(1, server.requests(PATH).size());
        assertThrows(ApiException.class, () -> transport(2).postJson(PATH, Map.of(), RequestOptions.retrySafeCall()));
        assertEquals(4, server.requests(PATH).size());
        assertThrows(ApiException.class, () -> transport(2).postJson(PATH, Map.of(), RequestOptions.withKey("k")));
        assertEquals(7, server.requests(PATH).size());
    }

    @Test
    void businessResultWithoutErrorCodeIsFinal() {
        server.token("t").on(PATH, r -> Response.json(503, "{\"result\":\"SOME_RESULT_CODE_NOT_READY\"}"));
        assertThrows(ApiException.class, () -> transport(2).postJson(PATH, Map.of(), RequestOptions.withKey("k")));
        assertEquals(1, server.requests(PATH).size());
        server.on(PATH, r -> Response.json(429, "{\"result\":\"\"}"));
        assertThrows(ApiException.class, () -> transport(2).postJson(PATH, Map.of(), RequestOptions.withKey("k")));
        assertEquals(4, server.requests(PATH).size());
        server.on(PATH, r -> Response.json(503, "{\"code\":\"ERROR_CODE_UNAVAILABLE\",\"result\":\"X\"}"));
        assertThrows(ApiException.class, () -> transport(2).postJson(PATH, Map.of(), RequestOptions.withKey("k")));
        assertEquals(7, server.requests(PATH).size());
    }

    @Test
    void decodesProtoJsonAndRateLimitErrors() {
        server.token("t").on(PATH, r -> Response.json(429,
            "{\"code\":\"ERROR_CODE_RATE_LIMITED\",\"detail\":\"slow down\","
            + "\"request_id\":\"req-body\",\"trace_id\":\"trace-1\",\"rate_limit\":{\"limit\":\"9007199254740993\"}}")
            .header("Retry-After", "7"));
        RateLimitException e = assertThrows(RateLimitException.class,
            () -> transport(0).postJson(PATH, Map.of(), RequestOptions.once()));
        assertEquals("ERROR_CODE_RATE_LIMITED", e.getCode());
        assertEquals("slow down", e.getApiMessage());
        assertEquals("req-body", e.getRequestId());
        assertEquals("7", e.getRetryAfter());
        assertEquals("trace-1", e.getDetails().get("trace_id"));
        assertEquals("9007199254740993", ((Map<?, ?>) e.getDetails().get("rate_limit")).get("limit"));
        assertFalse(e.getDetails().containsKey("field_violations"));

        server.on(PATH, r -> Response.of(502, "text/html", "<html>bad gateway</html>".getBytes(StandardCharsets.UTF_8))
            .header("X-Request-Id", "req-header"));
        ApiException plain = assertThrows(ApiException.class,
            () -> transport(0).postJson(PATH, Map.of(), RequestOptions.once()));
        assertEquals(ApiException.class, plain.getClass());
        assertNull(plain.getCode());
        assertEquals("Bad Gateway", plain.getApiMessage());
        assertEquals("req-header", plain.getRequestId());
        assertEquals("<html>bad gateway</html>", new String(plain.getBody(), StandardCharsets.UTF_8));
        assertEquals("API error (502): Bad Gateway", plain.getMessage());

        server.on(PATH, r -> Response.json(403, "{\"error\":{\"code\":\"INSUFFICIENT_SCOPE\"}}"));
        AuthenticationException scope = assertThrows(AuthenticationException.class,
            () -> transport(0).postJson(PATH, Map.of(), RequestOptions.once()));
        assertEquals("", scope.getApiMessage());

        server.on(PATH, r -> Response.json(429, "{\"error\":{\"code\":\"TOO_MANY_REQUESTS\",\"message\":\"m\"}}"));
        assertInstanceOf(RateLimitException.class,
            assertThrows(ApiException.class, () -> transport(0).postJson(PATH, Map.of(), RequestOptions.once())));
    }

    @Test
    void malformedSuccessBodyIsInvalidResponse() {
        server.token("t").on(PATH, r -> Response.json(200, "{not json"));
        assertThrows(InvalidResponseException.class,
            () -> transport(0).postJson(PATH, Map.of(), RequestOptions.once()));
        server.on(PATH, r -> Response.json(200, ""));
        assertNull(transport(0).postJson(PATH, Map.of(), RequestOptions.once()));
    }

    @Test
    void connectionFailuresAndTimeouts() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        String closed = "http://127.0.0.1:" + port;
        assertThrows(ConnectionException.class, () -> transport(closed, 0).postJson(PATH, Map.of(),
            RequestOptions.once()));

        server.token("t").on(PATH, r -> {
            Thread.sleep(2000);
            return Response.json(200, "{}");
        });
        Transport slow = new Transport(HttpClient.newHttpClient(), server.url(), tokens(server.url()), "ua",
            RetryConfig.none(), Duration.ofMillis(200), d -> { });
        long start = System.nanoTime();
        ConnectionException e = assertThrows(ConnectionException.class,
            () -> slow.postJson(PATH, Map.of(), RequestOptions.once()));
        assertTrue(e.getMessage().contains("timed out"));
        assertTrue(System.nanoTime() - start < Duration.ofMillis(1500).toNanos());
    }
}
