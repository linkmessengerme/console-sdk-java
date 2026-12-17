package me.linkmessenger.console;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The API returned a non-2xx HTTP status.
 *
 * <p>Subclasses specialize the error by its code: {@link AuthenticationException}, {@link IdempotencyException},
 * {@link RateLimitException} and, for receipts, {@code ReceiptResultException}.
 */
public class ApiException extends LinkException {
    private static final long serialVersionUID = 1L;

    /** The HTTP status. */
    private final int statusCode;
    /** The machine-readable error code, or {@code null}. */
    private final String code;
    /** The service's description. */
    private final String apiMessage;
    private final transient Map<String, Object> details;
    /** The request id, or {@code null}. */
    private final String requestId;
    /** The raw response body. */
    private final byte[] body;

    /**
     * Creates the exception. Normally only the SDK creates it.
     *
     * @param statusCode the HTTP status
     * @param code the error code, or {@code null} when the answer has none
     * @param apiMessage the error message from the API, or the HTTP reason phrase
     * @param details structured details, or {@code null}
     * @param requestId the request id, or {@code null}
     * @param body the raw response body (at most 1 MiB), or {@code null}
     */
    public ApiException(int statusCode, String code, String apiMessage, Map<String, Object> details,
            String requestId, byte[] body) {
        super(format(statusCode, code, apiMessage));
        this.statusCode = statusCode;
        this.code = code == null || code.isEmpty() ? null : code;
        this.apiMessage = apiMessage == null ? "" : apiMessage;
        this.details = details == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(details));
        this.requestId = requestId == null || requestId.isEmpty() ? null : requestId;
        this.body = body == null ? new byte[0] : body.clone();
    }

    private static String format(int statusCode, String code, String message) {
        String text = message == null ? "" : message;
        if (code == null || code.isEmpty()) {
            return "API error (" + statusCode + "): " + text;
        }
        return "API error " + code + " (" + statusCode + "): " + text;
    }

    /**
     * Returns the HTTP status code.
     *
     * @return the status, for example 404
     */
    public int getStatusCode() {
        return statusCode;
    }

    /**
     * Returns the error code, such as {@code INVALID_TOKEN} or {@code ERROR_CODE_NOT_FOUND}.
     *
     * @return the code, or {@code null} when the answer carried none
     */
    public String getCode() {
        return code;
    }

    /**
     * Returns the message sent by the API, or the HTTP reason phrase when there was none.
     *
     * @return the message, never {@code null}
     */
    public String getApiMessage() {
        return apiMessage;
    }

    /**
     * Returns structured details: the OTP error {@code details}, or for ProtoJSON errors {@code trace_id},
     * {@code field_violations} and {@code rate_limit} when present.
     *
     * @return an unmodifiable map, empty when there are no details
     */
    public Map<String, Object> getDetails() {
        return details == null ? Map.of() : details;
    }

    /**
     * Returns the {@code X-Request-Id} header, or the {@code request_id} of a ProtoJSON error.
     *
     * @return the request id, or {@code null}
     */
    public String getRequestId() {
        return requestId;
    }

    /**
     * Returns a copy of the raw response body (at most 1 MiB).
     *
     * @return the body bytes, empty when there was no body
     */
    public byte[] getBody() {
        return body.clone();
    }
}
