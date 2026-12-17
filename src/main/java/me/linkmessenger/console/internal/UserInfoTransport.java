package me.linkmessenger.console.internal;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.AuthenticationException;
import me.linkmessenger.console.ConfigException;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.RateLimitException;
import me.linkmessenger.console.ValidationException;

/**
 * GETs UserInfo with a caller-supplied user bearer. It never uses app tokens, never retries, never follows
 * redirects, sends no cookies and caches nothing.
 */
public final class UserInfoTransport {
    /** Maximum accepted response body. */
    public static final int MAX_BODY = 64 * 1024;
    private static final Pattern BEARER = Pattern.compile("^[A-Za-z0-9._~+/-]+=*$");
    private static final Pattern USER_PHONE = Pattern.compile("^\\+[0-9]{7,15}$");
    private static final String FAILED = "UserInfo request failed";

    private final String base;
    private final HttpClient http;
    private final String userAgent;
    private final Duration timeout;

    /**
     * Creates the transport.
     *
     * @param base the API origin
     * @param http the caller's HTTP client; a redirect-free, cookie-free copy is used when needed
     * @param userAgent the User-Agent header
     * @param timeout the request deadline
     */
    public UserInfoTransport(String base, HttpClient http, String userAgent, Duration timeout) {
        this.base = Credentials.trimRightSlash(base);
        this.http = withoutRedirectsOrCookies(http);
        this.userAgent = userAgent;
        this.timeout = timeout;
    }

    /**
     * Returns a client that neither follows redirects nor sends cookies, copying the caller's proxy, TLS,
     * authenticator, executor, version and connect timeout when the given client does either.
     *
     * @param client the caller's client
     * @return the client to use
     */
    public static HttpClient withoutRedirectsOrCookies(HttpClient client) {
        if (client.followRedirects() == HttpClient.Redirect.NEVER && client.cookieHandler().isEmpty()) {
            return client;
        }
        HttpClient.Builder builder = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .version(client.version())
            .sslContext(client.sslContext())
            .sslParameters(client.sslParameters());
        client.proxy().ifPresent(builder::proxy);
        client.authenticator().ifPresent(builder::authenticator);
        client.executor().ifPresent(builder::executor);
        client.connectTimeout().ifPresent(builder::connectTimeout);
        return builder.build();
    }

    /**
     * Validates a user access token without I/O.
     *
     * @param token the token
     * @throws ValidationException when the token is not a valid bearer value
     */
    public static void checkBearer(String token) {
        if (token == null || token.isEmpty() || token.length() > 8192 || !BEARER.matcher(token).matches()) {
            throw new ValidationException("a valid user access token is required");
        }
    }

    /**
     * Whether a token has the Mini App format: {@code ma_} plus 43 base64url characters.
     *
     * @param token the token
     * @return whether it is valid
     */
    public static boolean isMiniAppToken(String token) {
        if (token == null || token.length() != 46 || !token.startsWith("ma_")) {
            return false;
        }
        for (int i = 3; i < token.length(); i++) {
            char c = token.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                || c == '_' || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    /**
     * GETs a UserInfo document.
     *
     * @param path {@code /oauth/v1/userinfo} or {@code /miniapps/v1/userinfo}
     * @param token the user bearer
     * @return the decoded JSON object
     */
    public Map<?, ?> get(String path, String token) {
        checkBearer(token);
        if (!Origins.isTrustedUserInfoBase(base)) {
            throw new ConfigException("UserInfo requires a trusted HTTPS API origin (HTTP only on loopback)");
        }
        URI uri;
        HttpRequest request;
        try {
            uri = URI.create(base + path);
            request = HttpRequest.newBuilder(uri)
                .GET()
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-store")
                .header("User-Agent", userAgent)
                .build();
        } catch (IllegalArgumentException e) {
            // The JDK message may echo the bearer: never keep it.
            throw Http.invalidRequest(FAILED);
        }
        // Transport errors may echo the request; their cause is never attached.
        HttpResponse<byte[]> response = Http.send(http, request, MAX_BODY + 1, true, timeout, FAILED, false);
        if (!uri.equals(response.uri())) {
            throw new InvalidResponseException("invalid API response");
        }
        int status = response.statusCode();
        if (status != 200) {
            switch (status) {
                case 401:
                    throw new AuthenticationException(status, ErrorDecoder.INVALID_TOKEN, FAILED, null, null, null);
                case 403:
                    throw new AuthenticationException(status, ErrorDecoder.INSUFFICIENT_SCOPE, FAILED, null, null,
                        null);
                case 429:
                    throw new RateLimitException(status, ErrorDecoder.TOO_MANY_REQUESTS, FAILED, null, null, null,
                        null);
                default:
                    throw new ApiException(status, null, FAILED, null, null, null);
            }
        }
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        if (!isJson(contentType) || response.body().length > MAX_BODY) {
            throw new InvalidResponseException("invalid API response");
        }
        Object tree;
        try {
            tree = Json.parse(response.body());
        } catch (JsonException e) {
            throw new InvalidResponseException("invalid API response");
        }
        if (!(tree instanceof Map)) {
            throw new InvalidResponseException("invalid API response");
        }
        return (Map<?, ?>) tree;
    }

    /**
     * Validates an optional expected subject without I/O.
     *
     * @param expected the subject, or {@code null} for none
     * @throws ValidationException when empty or longer than 255 UTF-8 bytes
     */
    public static void checkExpectedSubject(String expected) {
        if (expected != null && (expected.isEmpty() || utf8Length(expected) > 255)) {
            throw new ValidationException("expected subject must be non-empty and at most 255 bytes");
        }
    }

    /**
     * Validates the identity fields of a UserInfo answer.
     *
     * @param sub the returned subject
     * @param phone the returned phone, or {@code null}
     * @param expected the expected subject, or {@code null}
     * @throws InvalidResponseException when the subject is missing, too long or different, or the phone is
     *     malformed
     */
    public static void checkIdentity(String sub, String phone, String expected) {
        if (sub.isEmpty() || utf8Length(sub) > 255 || (expected != null && !sub.equals(expected))
                || (phone != null && !USER_PHONE.matcher(phone).matches())) {
            throw new InvalidResponseException("invalid API response");
        }
    }

    /**
     * Returns the UTF-8 length of a string.
     *
     * @param s the string
     * @return the number of UTF-8 bytes
     */
    public static int utf8Length(String s) {
        return s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
    }

    /**
     * Whether a Content-Type header is {@code application/json} (parameters allowed).
     *
     * @param contentType the header value
     * @return whether the media type is JSON
     */
    public static boolean isJson(String contentType) {
        int semi = contentType.indexOf(';');
        String type = (semi < 0 ? contentType : contentType.substring(0, semi)).trim().toLowerCase(Locale.ROOT);
        return type.equals("application/json");
    }
}
