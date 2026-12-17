package me.linkmessenger.console.login;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.regex.Pattern;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.ConnectionException;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.LinkClient;
import me.linkmessenger.console.ValidationException;
import me.linkmessenger.console.internal.Base64Url;
import me.linkmessenger.console.internal.Ed25519;
import me.linkmessenger.console.internal.Http;
import me.linkmessenger.console.internal.Json;
import me.linkmessenger.console.internal.JsonException;
import me.linkmessenger.console.internal.Origins;
import me.linkmessenger.console.internal.UserInfoTransport;

/**
 * Verifies Link Login ID tokens and reads fresh UserInfo without an app private key. Thread-safe; reuse one
 * instance to share its bounded signing-key cache.
 *
 * <pre>{@code
 * LoginClient login = LoginClient.create(LoginConfig.builder()
 *     .issuer("https://api-sdk.linkmessenger.me")
 *     .clientIds("YOUR_IOS_LOGIN_CLIENT_ID", "YOUR_ANDROID_LOGIN_CLIENT_ID")
 *     .build());
 * IdTokenClaims identity = login.verifyIdToken(idToken, savedChallenge.nonce());
 * }</pre>
 *
 * <p>Signing keys come only from {@code <apiBaseUrl>/.well-known/openid-configuration} and its
 * {@code <apiBaseUrl>/oauth/v1/jwks.json}. Keys are cached for five minutes; an unknown {@code kid} triggers at most
 * one reload per 30 seconds; after a failed load the next attempt is allowed after one second; concurrent loads are
 * coalesced.
 */
public final class LoginClient {
    private static final Pattern NONCE = Pattern.compile("^[A-Za-z0-9_-]{32,256}$");
    private static final Pattern COMPACT = Pattern.compile("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$");
    private static final Pattern DEVICE_TRUST = Pattern.compile("^[a-z_]{1,32}$");
    private static final List<String> FORBIDDEN_HEADERS = List.of("crit", "b64", "jku", "jwk", "x5u", "x5c");
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Duration KEY_TTL = Duration.ofMinutes(5);
    private static final Duration REFETCH_AFTER = Duration.ofSeconds(30);
    private static final Duration RETRY_AFTER_FAILURE = Duration.ofSeconds(1);
    private static final long MAX_SAFE_INTEGER = 9007199254740991L;
    private static final int MAX_DOCUMENT = 65536;

    private final String issuer;
    private final String base;
    private final Set<String> clients;
    private final HttpClient http;
    private final Clock clock;
    private final String userAgent;
    private final LoginService userInfo;

    private final Object lock = new Object();
    private Map<String, PublicKey> keys = Map.of();
    private Instant expires = Instant.MIN;
    private Instant nextFetch = Instant.MIN;
    private CompletableFuture<Void> loading;
    private boolean keyLoadFailed;

    LoginClient(LoginConfig config, Clock clock) {
        if (config == null) {
            throw new InvalidLoginConfigException();
        }
        String iss = Origins.loginOrigin(config.getIssuer());
        if (iss == null || !iss.equals(config.getIssuer())) {
            throw new InvalidLoginConfigException();
        }
        String apiBase = config.getApiBaseUrl() == null || config.getApiBaseUrl().isEmpty()
            ? iss : config.getApiBaseUrl();
        String origin = Origins.loginOrigin(apiBase);
        List<String> ids = config.getClientIds();
        if (origin == null || ids.isEmpty() || ids.size() > 32) {
            throw new InvalidLoginConfigException();
        }
        Set<String> allowed = new HashSet<>();
        for (String id : ids) {
            if (id.isEmpty() || UserInfoTransport.utf8Length(id) > 40 || !id.strip().equals(id)
                    || !id.trim().equals(id)) {
                throw new InvalidLoginConfigException();
            }
            allowed.add(id);
        }
        this.issuer = iss;
        this.base = origin;
        this.clients = Set.copyOf(allowed);
        this.clock = clock;
        this.userAgent = "link-console-sdk-java/" + LinkClient.VERSION;
        HttpClient client = config.getHttpClient();
        this.http = client == null
            ? HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(TIMEOUT).build()
            : UserInfoTransport.withoutRedirectsOrCookies(client);
        this.userInfo = new LoginService(new UserInfoTransport(origin, this.http, userAgent, TIMEOUT));
    }

    /**
     * Creates a Login client.
     *
     * @param config the trusted configuration
     * @return the client
     * @throws InvalidLoginConfigException when the issuer, API origin or client ids are invalid
     */
    public static LoginClient create(LoginConfig config) {
        return new LoginClient(config, Clock.systemUTC());
    }

    /**
     * Reads fresh UserInfo with a Login user access token; see {@link LoginService#getUserInfo(String, String)}.
     *
     * @param accessToken the user access token
     * @return the user data
     * @throws ValidationException when the token is malformed (before any I/O)
     * @throws InvalidResponseException when the answer is malformed
     * @throws ApiException for non-200 answers
     */
    public LoginUserInfo getUserInfo(String accessToken) {
        return userInfo.getUserInfo(accessToken, null);
    }

    /**
     * Reads fresh UserInfo bound to the subject of a verified ID token.
     *
     * @param accessToken the user access token
     * @param expectedSubject usually {@link IdTokenClaims#subject()}
     * @return the user data
     * @throws ValidationException when the token or subject is malformed (before any I/O)
     * @throws InvalidResponseException when the answer is malformed or its subject differs
     * @throws ApiException for non-200 answers
     */
    public LoginUserInfo getUserInfo(String accessToken, String expectedSubject) {
        return userInfo.getUserInfo(accessToken, expectedSubject);
    }

    /**
     * Verifies a Login ID token: EdDSA signature and {@code kid}, configured issuer, exactly one allowed audience,
     * matching {@code azp}, subject, {@code iat}/{@code exp}/optional {@code nbf} with 30 seconds of clock
     * tolerance, and the expected nonce. Claims are checked before any network request.
     *
     * <p>The nonce must come from the one-use challenge your backend saved before sign-in, never from the token.
     * This method does not consume it: atomically consume the challenge yourself.
     *
     * @param rawJwt the compact ID token
     * @param expectedNonce the saved nonce, 32-256 base64url characters
     * @return the verified claims
     * @throws InvalidIdTokenException when the token is rejected
     * @throws LoginKeySourceException when discovery or the signing keys are unavailable
     * @throws ConnectionException when the calling thread is interrupted
     */
    public IdTokenClaims verifyIdToken(String rawJwt, String expectedNonce) {
        if (rawJwt == null || rawJwt.length() > 8192 || !COMPACT.matcher(rawJwt).matches()
                || expectedNonce == null || !NONCE.matcher(expectedNonce).matches()) {
            throw new InvalidIdTokenException();
        }
        String[] parts = rawJwt.split("\\.");
        Map<?, ?> header = segment(parts[0]);
        Map<?, ?> claims = segment(parts[1]);
        Object kid = header.get("kid");
        if (!(kid instanceof String) || ((String) kid).isEmpty() || UserInfoTransport.utf8Length((String) kid) > 128
                || !"EdDSA".equals(header.get("alg")) || !"JWT".equals(header.get("typ"))) {
            throw new InvalidIdTokenException();
        }
        for (String field : FORBIDDEN_HEADERS) {
            if (header.containsKey(field)) {
                throw new InvalidIdTokenException();
            }
        }
        // Reject wrong-purpose, issuer, audience, nonce and time before any network request.
        identity(claims, expectedNonce);
        PublicKey key = key((String) kid);
        byte[] signature = Base64Url.decode(parts[2]);
        byte[] signingInput = (parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII);
        if (signature == null || !Ed25519.verify(key, signingInput, signature)) {
            throw new InvalidIdTokenException();
        }
        checkInterrupted();
        return identity(claims, expectedNonce);
    }

    private static Map<?, ?> segment(String part) {
        byte[] bytes = Base64Url.decode(part);
        if (bytes == null) {
            throw new InvalidIdTokenException();
        }
        try {
            Object tree = Json.parse(bytes);
            if (tree instanceof Map) {
                return (Map<?, ?>) tree;
            }
        } catch (JsonException e) {
            throw new InvalidIdTokenException();
        }
        throw new InvalidIdTokenException();
    }

    private IdTokenClaims identity(Map<?, ?> m, String nonce) {
        String iss = text(m.get("iss"));
        String sub = text(m.get("sub"));
        String azp = text(m.get("azp"));
        String actualNonce = text(m.get("nonce"));
        List<String> aud = audience(m.get("aud"));
        boolean nonceMatches = MessageDigest.isEqual(actualNonce.getBytes(StandardCharsets.UTF_8),
            nonce.getBytes(StandardCharsets.UTF_8));
        if (aud == null || aud.size() != 1 || !clients.contains(aud.get(0)) || !azp.equals(aud.get(0))
                || !iss.equals(issuer) || sub.isEmpty() || UserInfoTransport.utf8Length(sub) > 255 || !nonceMatches) {
            throw new InvalidIdTokenException();
        }
        if (m.containsKey("token_use")) {
            throw new InvalidIdTokenException();
        }
        Object iatValue = m.get("iat");
        Object expValue = m.get("exp");
        long now = clock.instant().getEpochSecond();
        if (!(iatValue instanceof Long) || !(expValue instanceof Long)) {
            throw new InvalidIdTokenException();
        }
        long iat = (Long) iatValue;
        long exp = (Long) expValue;
        if (iat <= 0 || exp <= iat || exp > MAX_SAFE_INTEGER || iat > now + 30 || exp <= now - 30) {
            throw new InvalidIdTokenException();
        }
        if (m.containsKey("nbf")) {
            Object nbf = m.get("nbf");
            if (!(nbf instanceof Long) || (Long) nbf < 0 || (Long) nbf > now + 30) {
                throw new InvalidIdTokenException();
            }
        }
        // Informational: a claim of an unexpected shape means "not reported" and never rejects a valid token.
        Object trust = m.get("device_trust");
        String deviceTrust = trust instanceof String && DEVICE_TRUST.matcher((String) trust).matches()
            ? (String) trust : null;
        return new IdTokenClaims(iss, sub, aud.get(0), actualNonce, Instant.ofEpochSecond(iat),
            Instant.ofEpochSecond(exp), deviceTrust);
    }

    private static String text(Object value) {
        return value instanceof String ? (String) value : "";
    }

    private static List<String> audience(Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof String) {
            return List.of((String) value);
        }
        if (value instanceof List) {
            List<?> list = (List<?>) value;
            String[] out = new String[list.size()];
            for (int i = 0; i < out.length; i++) {
                if (!(list.get(i) instanceof String)) {
                    return null;
                }
                out[i] = (String) list.get(i);
            }
            return List.of(out);
        }
        return null;
    }

    private static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) {
            throw new ConnectionException("interrupted");
        }
    }

    private PublicKey key(String kid) {
        while (true) {
            checkInterrupted();
            CompletableFuture<Void> wait = null;
            CompletableFuture<Void> mine = null;
            Instant started;
            synchronized (lock) {
                started = clock.instant();
                PublicKey cached = keys.get(kid);
                if (cached != null && started.isBefore(expires)) {
                    return cached;
                }
                if (loading != null) {
                    wait = loading;
                } else {
                    if (started.isBefore(nextFetch)) {
                        if (keyLoadFailed) {
                            throw new LoginKeySourceException();
                        }
                        throw new InvalidIdTokenException();
                    }
                    loading = new CompletableFuture<>();
                    mine = loading;
                }
            }
            if (wait != null) {
                try {
                    wait.get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ConnectionException("interrupted");
                } catch (ExecutionException e) {
                    // The loader records the outcome; loop to read it.
                }
                continue;
            }
            Map<String, PublicKey> loaded = null;
            try {
                loaded = loadKeys();
            } catch (RuntimeException e) {
                loaded = null;
            }
            PublicKey found;
            synchronized (lock) {
                keyLoadFailed = loaded == null;
                if (loaded != null) {
                    keys = loaded;
                    expires = started.plus(KEY_TTL);
                    nextFetch = started.plus(REFETCH_AFTER);
                } else {
                    nextFetch = Thread.currentThread().isInterrupted()
                        ? Instant.MIN : clock.instant().plus(RETRY_AFTER_FAILURE);
                }
                loading = null;
                found = keys.get(kid);
            }
            mine.complete(null);
            if (loaded == null) {
                checkInterrupted();
                throw new LoginKeySourceException();
            }
            if (found == null) {
                throw new InvalidIdTokenException();
            }
            return found;
        }
    }

    private Map<String, PublicKey> loadKeys() {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        Map<?, ?> discovery = publicJson(base + "/.well-known/openid-configuration", deadline);
        String jwksUri = optString(discovery, "jwks_uri");
        boolean eddsa = false;
        Object algorithms = discovery.get("id_token_signing_alg_values_supported");
        if (algorithms != null) {
            if (!(algorithms instanceof List)) {
                throw new LoginKeySourceException();
            }
            for (Object alg : (List<?>) algorithms) {
                if (!(alg instanceof String)) {
                    throw new LoginKeySourceException();
                }
                eddsa = eddsa || "EdDSA".equals(alg);
            }
        }
        if (!issuer.equals(optString(discovery, "issuer")) || !(base + "/oauth/v1/jwks.json").equals(jwksUri)
                || !eddsa) {
            throw new LoginKeySourceException();
        }
        Map<?, ?> set = publicJson(jwksUri, deadline);
        Object list = set.get("keys");
        if (list != null && !(list instanceof List)) {
            throw new LoginKeySourceException();
        }
        List<?> entries = list == null ? List.of() : (List<?>) list;
        if (entries.isEmpty() || entries.size() > 32) {
            throw new LoginKeySourceException();
        }
        Map<String, PublicKey> out = new HashMap<>();
        for (Object entry : entries) {
            if (!(entry instanceof Map)) {
                throw new LoginKeySourceException();
            }
            Map<?, ?> k = (Map<?, ?>) entry;
            String kid = optString(k, "kid");
            Object ops = k.get("key_ops");
            boolean opsOk = ops == null || (ops instanceof List && ((List<?>) ops).size() == 1
                && "verify".equals(((List<?>) ops).get(0)));
            if (ops instanceof List) {
                for (Object op : (List<?>) ops) {
                    if (!(op instanceof String)) {
                        throw new LoginKeySourceException();
                    }
                }
            } else if (ops != null) {
                throw new LoginKeySourceException();
            }
            if (kid.isEmpty() || UserInfoTransport.utf8Length(kid) > 128 || out.containsKey(kid)
                    || !"OKP".equals(optString(k, "kty")) || !"Ed25519".equals(optString(k, "crv"))
                    || !"EdDSA".equals(optString(k, "alg")) || !"sig".equals(optString(k, "use"))
                    || k.containsKey("d") || !opsOk) {
                throw new LoginKeySourceException();
            }
            byte[] raw = Base64Url.decodeStrict(optString(k, "x"));
            if (raw == null || raw.length != 32) {
                throw new LoginKeySourceException();
            }
            try {
                out.put(kid, Ed25519.publicKeyFromRaw(raw));
            } catch (GeneralSecurityException e) {
                throw new LoginKeySourceException();
            }
        }
        return out;
    }

    /** A string field; absent or {@code null} is empty, another type rejects the document. */
    private static String optString(Map<?, ?> m, String key) {
        Object value = m.get(key);
        if (value == null) {
            return "";
        }
        if (!(value instanceof String)) {
            throw new LoginKeySourceException();
        }
        return (String) value;
    }

    private Map<?, ?> publicJson(String target, long deadline) {
        long remaining = deadline - System.nanoTime();
        if (remaining <= 0) {
            throw new LoginKeySourceException();
        }
        URI uri;
        HttpRequest request;
        try {
            uri = URI.create(target);
            request = HttpRequest.newBuilder(uri)
                .GET()
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .build();
        } catch (IllegalArgumentException e) {
            throw new LoginKeySourceException();
        }
        HttpResponse<byte[]> response;
        try {
            response = Http.send(http, request, MAX_DOCUMENT + 1, true, Duration.ofNanos(remaining),
                "key source request failed", false);
        } catch (ConnectionException e) {
            throw new LoginKeySourceException();
        }
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        if (response.statusCode() != 200 || !UserInfoTransport.isJson(contentType) || !uri.equals(response.uri())
                || response.body().length > MAX_DOCUMENT) {
            throw new LoginKeySourceException();
        }
        try {
            Object tree = Json.parse(response.body());
            if (tree instanceof Map) {
                return (Map<?, ?>) tree;
            }
        } catch (JsonException e) {
            throw new LoginKeySourceException();
        }
        throw new LoginKeySourceException();
    }
}
