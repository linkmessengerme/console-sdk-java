package me.linkmessenger.console.receipts;

/**
 * Create (409): the key or the external id was already used with a different request. Short code {@code
 * IDEMPOTENCY_CONFLICT}.
 */
public class ReceiptIdempotencyConflictException extends ReceiptResultException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception. Normally only the SDK creates it.
     *
     * @param statusCode the HTTP status
     * @param message the description
     * @param requestId the request id, or {@code null}
     * @param body the raw response body
     * @param result the full wire code
     * @param receipt the receipt attached to the refusal, or {@code null}
     */
    public ReceiptIdempotencyConflictException(int statusCode, String message, String requestId, byte[] body,
            String result,
            ReceiptRef receipt) {
        super(statusCode, "IDEMPOTENCY_CONFLICT", message, requestId, body, result, receipt);
    }
}
