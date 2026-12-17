package me.linkmessenger.console.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import me.linkmessenger.console.ConnectionException;
import me.linkmessenger.console.FakeServer;
import me.linkmessenger.console.FakeServer.Response;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.LinkException;
import me.linkmessenger.console.TestKeys;
import me.linkmessenger.console.TestSupport.MutableClock;
import me.linkmessenger.console.internal.Json;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LoginClientTest {
    private static final String ISSUER = "https://issuer.example.test";
    private static final String NONCE = "n".repeat(43);
    private static final long NOW = 1791792000L;

    private final List<Fixture> fixtures = new ArrayList<>();

    @AfterEach
    void close() {
        fixtures.forEach(f -> f.server.close());
    }

    /** A fake regional API serving discovery, JWKS and UserInfo, with mutable answers. */
    private final class Fixture {
        final FakeServer server = new FakeServer();
        final MutableClock clock = new MutableClock(Instant.ofEpochSecond(NOW));
        final AtomicInteger calls = new AtomicInteger();
        volatile TestKeys signer = TestKeys.generate();
        volatile int status = 200;
        final Map<String, Object> discovery = new LinkedHashMap<>();
        final Map<String, Object> jwks = new LinkedHashMap<>();
        final Map<String, Object> profile = new LinkedHashMap<>();
        final LoginClient client;

        Fixture() {
            fixtures.add(this);
            discovery.put("issuer", ISSUER);
            discovery.put("jwks_uri", server.url() + "/oauth/v1/jwks.json");
            discovery.put("id_token_signing_alg_values_supported", List.of("EdDSA"));
            jwks.put("keys", new ArrayList<>(List.of(jwk("key1", signer))));
            profile.put("sub", "user1");
            profile.put("name", "Test");
            profile.put("phone_number", "+85251234567");
            server.on("/.well-known/openid-configuration", r -> answer(r, discovery));
            server.on("/oauth/v1/jwks.json", r -> answer(r, jwks));
            server.on("/oauth/v1/userinfo", r -> answer(r, profile));
            client = new LoginClient(LoginConfig.builder().issuer(ISSUER).apiBaseUrl(server.url())
                .clientIds("ios-client", "android-client").build(), clock);
        }

        private Response answer(FakeServer.Request r, Map<String, Object> body) {
            calls.incrementAndGet();
            if (r.header("Cookie") != null) {
                throw new AssertionError("sent a cookie");
            }
            if (r.path().endsWith("userinfo")) {
                assertEquals("Bearer user-access", r.header("Authorization"));
            } else {
                assertNull(r.header("Authorization"), "sent credentials to the key source");
            }
            synchronized (this) {
                return Response.json(status, Json.write(body));
            }
        }

        String token(BiConsumer<Map<String, Object>, Map<String, Object>> change) {
            Map<String, Object> claims = new LinkedHashMap<>();
            claims.put("iss", ISSUER);
            claims.put("sub", "user1");
            claims.put("aud", List.of("ios-client"));
            claims.put("azp", "ios-client");
            claims.put("nonce", NONCE);
            claims.put("iat", clock.instant().getEpochSecond());
            claims.put("exp", clock.instant().getEpochSecond() + 300);
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("alg", "EdDSA");
            header.put("typ", "JWT");
            header.put("kid", "key1");
            if (change != null) {
                change.accept(claims, header);
            }
            return signer.jwt(header, claims);
        }
    }

    private static Map<String, Object> jwk(String kid, TestKeys keys) {
        Map<String, Object> k = new LinkedHashMap<>();
        k.put("kid", kid);
        k.put("kty", "OKP");
        k.put("crv", "Ed25519");
        k.put("alg", "EdDSA");
        k.put("use", "sig");
        k.put("x", keys.jwkX());
        return k;
    }

    @Test
    void verifyIdTokenAndSubjectBoundUserInfo() throws Exception {
        Fixture f = new Fixture();
        String raw = f.token(null);
        List<Thread> threads = new ArrayList<>();
        List<Throwable> errors = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Thread t = new Thread(() -> {
                try {
                    IdTokenClaims claims = f.client.verifyIdToken(raw, NONCE);
                    assertEquals("user1", claims.subject());
                    assertEquals("ios-client", claims.clientId());
                } catch (Throwable e) {
                    synchronized (errors) {
                        errors.add(e);
                    }
                }
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) {
            t.join();
        }
        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(2, f.calls.get(), "expected one discovery and one JWKS fetch");
        IdTokenClaims claims = f.client.verifyIdToken(raw, NONCE);
        assertEquals(ISSUER, claims.issuer());
        assertEquals(NONCE, claims.nonce());
        assertEquals(Instant.ofEpochSecond(NOW), claims.issuedAt());
        assertEquals(Instant.ofEpochSecond(NOW + 300), claims.expiresAt());
        assertNull(claims.deviceTrust());

        LoginUserInfo profile = f.client.getUserInfo("user-access", "user1");
        assertEquals("+85251234567", profile.phoneNumber());
        assertNull(profile.phoneNumberVerified());
        f.profile.put("sub", "other");
        assertThrows(InvalidResponseException.class, () -> f.client.getUserInfo("user-access", "user1"));
    }

    @Test
    void rejectsInvalidClaimsBeforeNetwork() {
        Map<String, BiConsumer<Map<String, Object>, Map<String, Object>>> cases = new LinkedHashMap<>();
        cases.put("issuer", (p, h) -> p.put("iss", "https://evil.test"));
        cases.put("audience", (p, h) -> p.put("aud", "other-client"));
        cases.put("multiple audiences", (p, h) -> p.put("aud", List.of("ios-client", "android-client")));
        cases.put("audience type", (p, h) -> p.put("aud", List.of(7L)));
        cases.put("authorized party", (p, h) -> p.put("azp", "android-client"));
        cases.put("missing azp", (p, h) -> p.remove("azp"));
        cases.put("missing subject", (p, h) -> p.remove("sub"));
        cases.put("long subject", (p, h) -> p.put("sub", "s".repeat(256)));
        cases.put("nonce", (p, h) -> p.put("nonce", "x".repeat(43)));
        cases.put("refresh token", (p, h) -> p.remove("nonce"));
        cases.put("access token", (p, h) -> p.put("token_use", "access"));
        cases.put("expired", (p, h) -> {
            p.put("iat", 1791791600L);
            p.put("exp", 1791791900L);
        });
        cases.put("future", (p, h) -> p.put("iat", 1791792100L));
        cases.put("missing expiration", (p, h) -> p.remove("exp"));
        cases.put("fractional time", (p, h) -> p.put("iat", 1791792000.5));
        cases.put("unsafe expiration", (p, h) -> p.put("exp", 9007199254740992L));
        cases.put("not before", (p, h) -> p.put("nbf", 1791792100L));
        cases.put("null not before", (p, h) -> p.put("nbf", null));
        cases.put("jku", (p, h) -> h.put("jku", "https://evil.test/keys"));
        cases.put("critical", (p, h) -> h.put("crit", List.of()));
        cases.put("wrong type", (p, h) -> h.put("typ", "at+jwt"));
        cases.put("wrong algorithm", (p, h) -> h.put("alg", "ES256"));
        cases.put("missing kid", (p, h) -> h.remove("kid"));
        cases.put("long kid", (p, h) -> h.put("kid", "k".repeat(129)));
        cases.forEach((name, change) -> {
            Fixture f = new Fixture();
            String raw = f.token(change);
            assertThrows(InvalidIdTokenException.class, () -> f.client.verifyIdToken(raw, NONCE), name);
            assertEquals(0, f.calls.get(), name + ": invalid claims fetched keys");
        });
    }

    @Test
    void acceptsStringAudienceAndValidNotBefore() {
        Fixture f = new Fixture();
        IdTokenClaims claims = f.client.verifyIdToken(f.token((p, h) -> {
            p.put("aud", "android-client");
            p.put("azp", "android-client");
            p.put("nbf", NOW + 20);
            p.put("iat", NOW + 25);
        }), NONCE);
        assertEquals("android-client", claims.clientId());
    }

    @Test
    void cryptographyAndCacheRotation() {
        Fixture f = new Fixture();
        assertEquals("user1", f.client.verifyIdToken(f.token(null), NONCE).subject());
        TestKeys other = TestKeys.generate();
        f.signer = other;
        assertThrows(InvalidIdTokenException.class, () -> f.client.verifyIdToken(f.token(null), NONCE));
        f.jwks.put("keys", List.of(jwk("key2", other)));
        String newToken = f.token((p, h) -> h.put("kid", "key2"));
        for (int i = 0; i < 10; i++) {
            assertThrows(InvalidIdTokenException.class, () -> f.client.verifyIdToken(newToken, NONCE));
        }
        assertEquals(2, f.calls.get(), "unknown kid bypassed the cooldown");
        f.clock.advance(Duration.ofSeconds(31));
        f.client.verifyIdToken(newToken, NONCE);
        assertEquals(4, f.calls.get(), "keys did not rotate");
        f.clock.advance(Duration.ofSeconds(301));
        f.status = 503;
        String later = f.token((p, h) -> h.put("kid", "key2"));
        assertThrows(LoginKeySourceException.class, () -> f.client.verifyIdToken(later, NONCE));
        int afterFailure = f.calls.get();
        assertThrows(LoginKeySourceException.class, () -> f.client.verifyIdToken(later, NONCE));
        assertEquals(afterFailure, f.calls.get(), "a failed load is retried only after one second");
        f.status = 200;
        f.clock.advance(Duration.ofMillis(1100));
        f.client.verifyIdToken(f.token((p, h) -> h.put("kid", "key2")), NONCE);
    }

    @Test
    void tamperedSignatureIsRejected() {
        Fixture f = new Fixture();
        String raw = f.token(null);
        String[] parts = raw.split("\\.");
        char c = parts[2].charAt(5);
        String tampered = parts[0] + "." + parts[1] + "." + parts[2].substring(0, 5) + (c == 'A' ? 'B' : 'A')
            + parts[2].substring(6);
        assertThrows(InvalidIdTokenException.class, () -> f.client.verifyIdToken(tampered, NONCE));
    }

    @Test
    void untrustedKeySourceAndInputs() {
        List<Consumer<Fixture>> changes = Arrays.asList(
            f -> f.discovery.put("issuer", "https://other.test"),
            f -> f.discovery.put("jwks_uri", "https://other.test/keys"),
            f -> f.discovery.put("id_token_signing_alg_values_supported", List.of("RS256")),
            f -> f.status = 302,
            f -> f.jwks.put("keys", List.of(jwk("key1", f.signer), jwk("key1", f.signer))),
            f -> keyField(f, "d", "private"),
            f -> keyField(f, "x", "bad"),
            f -> keyField(f, "key_ops", List.of("sign")),
            f -> keyField(f, "use", "enc"),
            f -> f.jwks.put("keys", List.of()));
        for (Consumer<Fixture> change : changes) {
            Fixture f = new Fixture();
            change.accept(f);
            assertThrows(LoginKeySourceException.class, () -> f.client.verifyIdToken(f.token(null), NONCE));
        }
        Fixture ops = new Fixture();
        keyField(ops, "key_ops", List.of("verify"));
        ops.client.verifyIdToken(ops.token(null), NONCE);

        Fixture f = new Fixture();
        for (String raw : new String[] {"", "opaque-access", "a".repeat(8193), "eyJhbGciOiJub25lIn0.e30.eA", null}) {
            assertThrows(InvalidIdTokenException.class, () -> f.client.verifyIdToken(raw, NONCE));
        }
        assertThrows(InvalidIdTokenException.class, () -> f.client.verifyIdToken(f.token(null), ""));
        assertThrows(InvalidIdTokenException.class, () -> f.client.verifyIdToken(f.token(null), "short"));
        Thread.currentThread().interrupt();
        try {
            assertThrows(ConnectionException.class, () -> f.client.verifyIdToken(f.token(null), NONCE));
        } finally {
            assertTrue(Thread.interrupted());
        }
        assertEquals(0, f.calls.get(), "invalid input made a request");

        for (String origin : new String[] {"", "http://public.test", "https://user:pass@example.test", ISSUER + "/path",
            ISSUER + "/", ISSUER + "?", ISSUER + "#x", " " + ISSUER, null}) {
            assertThrows(InvalidLoginConfigException.class,
                () -> LoginClient.create(LoginConfig.builder().issuer(origin).clientIds("ios-client").build()), origin);
        }
        assertThrows(InvalidLoginConfigException.class,
            () -> LoginClient.create(LoginConfig.builder().issuer(ISSUER).clientIds().build()));
        assertThrows(InvalidLoginConfigException.class,
            () -> LoginClient.create(LoginConfig.builder().issuer(ISSUER).clientIds("c".repeat(41)).build()));
        assertThrows(InvalidLoginConfigException.class,
            () -> LoginClient.create(LoginConfig.builder().issuer(ISSUER).clientIds(" ios").build()));
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 33; i++) {
            many.add("client-" + i);
        }
        assertThrows(InvalidLoginConfigException.class,
            () -> LoginClient.create(LoginConfig.builder().issuer(ISSUER).clientIds(many).build()));
        assertThrows(InvalidLoginConfigException.class, () -> LoginClient.create(LoginConfig.builder().issuer(ISSUER)
            .apiBaseUrl("http://regional.example.test").clientIds("ios-client").build()));
        LoginClient.create(LoginConfig.builder().issuer(ISSUER).apiBaseUrl("https://regional.example.test/")
            .clientIds("ios-client").build());
    }

    @Test
    void malformedKeySourceAnswersRaiseOnlyLinkExceptions() {
        String[] values = {"null", "0", "-1", "9223372036854775807", "92233720368547758070", "1.5", "1e400", "true",
            "\"\"", "\"x\"", "\"\\u0000\"", "[]", "[null]", "[1,\"a\",{}]", "{}", "{\"a\":[]}"};
        List<String> bodies = new ArrayList<>(List.of("", "null", "[]", "{", "\"x\"", "[".repeat(5000)));
        for (String v : values) {
            bodies.add("{\"issuer\":" + v + ",\"jwks_uri\":" + v + ",\"id_token_signing_alg_values_supported\":" + v
                + ",\"keys\":" + v + "}");
            bodies.add("{\"keys\":[{\"kid\":" + v + ",\"kty\":" + v + ",\"crv\":" + v + ",\"alg\":" + v
                + ",\"use\":" + v + ",\"x\":" + v + ",\"key_ops\":" + v + "}]}");
            bodies.add("{\"keys\":[" + v + "]}");
        }
        Fixture f = new Fixture();
        String goodDiscovery = Json.write(f.discovery);
        int checked = 0;
        for (String path : new String[] {"/.well-known/openid-configuration", "/oauth/v1/jwks.json"}) {
            for (String body : bodies) {
                f.server.on("/.well-known/openid-configuration", r -> Response.json(200, goodDiscovery));
                f.server.on(path, r -> Response.json(200, body));
                f.clock.advance(Duration.ofMinutes(10));
                String raw = f.token(null);
                try {
                    f.client.verifyIdToken(raw, NONCE);
                } catch (LinkException e) {
                    checked++;
                    continue;
                } catch (RuntimeException e) {
                    throw new AssertionError(path + " body " + body + ": " + e.getClass().getName() + " escaped", e);
                }
                checked++;
            }
        }
        assertEquals(2 * bodies.size(), checked);
        // A login origin with '_' cannot be reached by java.net.http: rejected as configuration, not per request.
        assertThrows(InvalidLoginConfigException.class, () -> LoginClient.create(LoginConfig.builder()
            .issuer("https://login_srv.example.test").clientIds("ios-client").build()));
    }

    @SuppressWarnings("unchecked")
    private static void keyField(Fixture f, String name, Object value) {
        List<Object> keys = new ArrayList<>((List<Object>) f.jwks.get("keys"));
        Map<String, Object> first = new LinkedHashMap<>((Map<String, Object>) keys.get(0));
        first.put(name, value);
        keys.set(0, first);
        f.jwks.put("keys", keys);
    }

    @Test
    void deviceTrustIsOptionalAndNeverRejectsAToken() {
        Object[][] cases = {
            {"verified", DeviceTrust.VERIFIED}, {"unlocked", DeviceTrust.UNLOCKED}, {"mismatch", DeviceTrust.MISMATCH},
            {"none", DeviceTrust.NONE}, {"a_later_level", "a_later_level"}, {null, null}, {7L, null}, {true, null},
            {Map.of("level", "verified"), null}, {"Not A Level", null}, {"", null}, {"a".repeat(33), null},
        };
        for (Object[] tc : cases) {
            Fixture f = new Fixture();
            String raw = f.token((p, h) -> {
                if (tc[0] != null) {
                    p.put("device_trust", tc[0]);
                }
                // Claims this SDK version does not know are ignored.
                p.put("some_future_claim", Map.of("version", 2L));
            });
            IdTokenClaims claims = f.client.verifyIdToken(raw, NONCE);
            assertEquals(tc[1], claims.deviceTrust(), String.valueOf(tc[0]));
            assertEquals("user1", claims.subject());
        }
    }
}
