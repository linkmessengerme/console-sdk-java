package me.linkmessenger.console.internal;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.ConnectionException;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.LinkException;
import me.linkmessenger.console.RetryConfig;
import me.linkmessenger.console.ValidationException;

/** Sends authenticated JSON product requests with app tokens of one scope. Thread-safe. */
public final class Transport {
    private final HttpClient http;
    private final URI baseUrl;
    private final TokenSource tokens;
    private final String userAgent;
    private final RetryConfig retry;
    private final Duration timeout;
    private final Sleeper sleeper;

    /**
     * Creates a transport.
     *
     * @param http the HTTP client
     * @param baseUrl the API base URL
     * @param tokens the token source of the scope
     * @param userAgent the User-Agent header
     * @param retry the retry policy
     * @param timeout the per-attempt deadline, or {@code null} for none
     * @param sleeper waits between retries
     */
    public Transport(HttpClient http, String baseUrl, TokenSource tokens, String userAgent, RetryConfig retry,
            Duration timeout, Sleeper sleeper) {
        this.http = http;
        this.baseUrl = Credentials.validateUrl(Credentials.trimRightSlash(baseUrl == null ? "" : baseUrl.trim()),
            "api_base_url");
        this.tokens = tokens;
        this.userAgent = userAgent;
        this.retry = retry;
        this.timeout = timeout;
        this.sleeper = sleeper;
    }

    /**
     * POSTs a JSON body and returns the decoded answer.
     *
     * @param path the path below the base URL
     * @param body the request body tree
     * @param options key and retry options
     * @return the decoded JSON tree, or {@code null} for an empty body
     * @throws LinkException on any failure; non-2xx answers become {@link ApiException} classes
     */
    public Object postJson(String path, Map<String, ?> body, RequestOptions options) {
        byte[] bytes;
        try {
            bytes = Json.writeBytes(body);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("encode request body: " + e.getMessage());
        }
        int attempts = 1;
        if ((options.idempotencyKey() != null || options.retrySafe()) && retry.maxRetries() > 0) {
            attempts += retry.maxRetries();
        }
        LinkException last = null;
        for (int attempt = 0; attempt < attempts; attempt++) {
            if (attempt > 0) {
                try {
                    sleeper.sleep(backoff(attempt));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ConnectionException("request interrupted");
                }
            }
            try {
                return doOnce(path, bytes, options);
            } catch (LinkException e) {
                last = e;
                if (!isRetryable(e)) {
                    throw e;
                }
            }
        }
        throw last;
    }

    private Object doOnce(String path, byte[] body, RequestOptions options) {
        URI uri = resolve(path);
        String token = tokens.token();
        HttpResponse<byte[]> response = send(uri, body, token, options.idempotencyKey());
        if (response.statusCode() == 401) {
            // The token may have expired or been revoked since it was cached: re-mint once.
            tokens.invalidate();
            String fresh = null;
            try {
                fresh = tokens.token();
            } catch (LinkException e) {
                fresh = null;
            }
            if (fresh != null && !fresh.equals(token)) {
                response = send(uri, body, fresh, options.idempotencyKey());
            }
        }
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw ErrorDecoder.decode(status, response.headers(), response.body());
        }
        if (response.body().length == 0) {
            return null;
        }
        try {
            return Json.parse(response.body());
        } catch (JsonException e) {
            throw new InvalidResponseException("decode response body: " + e.getMessage());
        }
    }

    private HttpResponse<byte[]> send(URI uri, byte[] body, String token, String idempotencyKey) {
        HttpRequest request;
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .header("Authorization", "Bearer " + token);
            if (idempotencyKey != null) {
                builder.header("Idempotency-Key", idempotencyKey);
            }
            request = builder.build();
        } catch (IllegalArgumentException e) {
            // The JDK message may echo a header value (the bearer): never keep it.
            throw Http.invalidRequest("request failed");
        }
        return Http.send(http, request, Http.MAX_BODY, false, timeout, "request failed", true);
    }

    private URI resolve(String path) {
        String base = baseUrl.getRawPath() == null ? "" : Credentials.trimRightSlash(baseUrl.getRawPath());
        String suffix = "/" + path.replaceAll("^/+", "");
        String query = baseUrl.getRawQuery() == null ? "" : "?" + baseUrl.getRawQuery();
        return URI.create(baseUrl.getScheme() + "://" + baseUrl.getRawAuthority() + base + suffix + query);
    }

    private Duration backoff(int attempt) {
        long base = retry.initialBackoff().toNanos();
        long max = retry.maxBackoff().toNanos();
        int shift = attempt - 1;
        long delay = max;
        if (shift < 63) {
            long shifted = base << shift;
            if (shifted > 0 && (shifted >> shift) == base && shifted <= max) {
                delay = shifted;
            }
        }
        if (delay <= 1) {
            return Duration.ofNanos(delay);
        }
        long half = delay / 2;
        return Duration.ofNanos(half + ThreadLocalRandom.current().nextLong(half));
    }

    static boolean isRetryable(LinkException e) {
        if (e instanceof ConnectionException) {
            return true;
        }
        if (!(e instanceof ApiException)) {
            return false;
        }
        ApiException api = (ApiException) e;
        if (isDomainResult(api)) {
            return false;
        }
        switch (api.getStatusCode()) {
            case 408:
            case 429:
            case 500:
            case 502:
            case 503:
            case 504:
                return true;
            case 409:
                return ErrorDecoder.IDEMPOTENCY_KEY_CONFLICT.equals(api.getCode())
                    && "request_in_progress".equals(api.getDetails().get("reason"));
            default:
                return false;
        }
    }

    /**
     * A business refusal: a body with a non-empty {@code result} code (for example a receipt recipient limit) and
     * no error code. The same request gets the same answer, so it is final and never retried, even with 429 or 503.
     */
    private static boolean isDomainResult(ApiException api) {
        byte[] body = api.getBody();
        if (api.getCode() != null || body.length == 0) {
            return false;
        }
        Object tree;
        try {
            tree = Json.parse(body);
        } catch (JsonException ex) {
            return false;
        }
        if (!(tree instanceof Map)) {
            return false;
        }
        Object result = ((Map<?, ?>) tree).get("result");
        return result instanceof String && !((String) result).isEmpty();
    }
}
