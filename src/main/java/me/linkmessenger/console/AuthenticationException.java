package me.linkmessenger.console;

import java.util.Map;

/**
 * The bearer was rejected or access was denied: {@code INVALID_TOKEN}, {@code INSUFFICIENT_SCOPE},
 * {@code ERROR_CODE_UNAUTHENTICATED}, {@code ERROR_CODE_PERMISSION_DENIED}, or a 4xx answer of the token endpoint.
 */
public class AuthenticationException extends ApiException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception. Normally only the SDK creates it.
     *
     * @param statusCode the HTTP status
     * @param code the error code, or {@code null}
     * @param apiMessage the error message
     * @param details structured details, or {@code null}
     * @param requestId the request id, or {@code null}
     * @param body the raw response body, or {@code null}
     */
    public AuthenticationException(int statusCode, String code, String apiMessage, Map<String, Object> details,
            String requestId, byte[] body) {
        super(statusCode, code, apiMessage, details, requestId, body);
    }
}
