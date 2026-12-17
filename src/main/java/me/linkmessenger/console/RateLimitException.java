package me.linkmessenger.console;

import java.util.Map;

/** The rate limit was exceeded ({@code TOO_MANY_REQUESTS} or {@code ERROR_CODE_RATE_LIMITED}). */
public class RateLimitException extends ApiException {
    private static final long serialVersionUID = 1L;

    /** The {@code Retry-After} header, or {@code null}. */
    private final String retryAfter;

    /**
     * Creates the exception. Normally only the SDK creates it.
     *
     * @param statusCode the HTTP status
     * @param code the error code
     * @param apiMessage the error message
     * @param details structured details, or {@code null}
     * @param requestId the request id, or {@code null}
     * @param body the raw response body, or {@code null}
     * @param retryAfter the raw {@code Retry-After} header, or {@code null}
     */
    public RateLimitException(int statusCode, String code, String apiMessage, Map<String, Object> details,
            String requestId, byte[] body, String retryAfter) {
        super(statusCode, code, apiMessage, details, requestId, body);
        this.retryAfter = retryAfter == null || retryAfter.isEmpty() ? null : retryAfter;
    }

    /**
     * Returns the raw {@code Retry-After} header value.
     *
     * @return the header value, or {@code null} when the API sent none
     */
    public String getRetryAfter() {
        return retryAfter;
    }
}
