package me.linkmessenger.console;

import java.util.Map;

/** The idempotency key was reused with a different request ({@code IDEMPOTENCY_KEY_CONFLICT}). */
public class IdempotencyException extends ApiException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception. Normally only the SDK creates it.
     *
     * @param statusCode the HTTP status
     * @param code the error code
     * @param apiMessage the error message
     * @param details structured details, or {@code null}
     * @param requestId the request id, or {@code null}
     * @param body the raw response body, or {@code null}
     */
    public IdempotencyException(int statusCode, String code, String apiMessage, Map<String, Object> details,
            String requestId, byte[] body) {
        super(statusCode, code, apiMessage, details, requestId, body);
    }
}
