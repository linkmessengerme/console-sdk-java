package me.linkmessenger.console.receipts;

/**
 * Create (503): the receipt sender is not ready. Not retried by the SDK; try again later with the same idempotency
 * key. Short code {@code SENDER_NOT_READY}.
 */
public class SenderNotReadyException extends ReceiptResultException {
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
    public SenderNotReadyException(int statusCode, String message, String requestId, byte[] body, String result,
            ReceiptRef receipt) {
        super(statusCode, "SENDER_NOT_READY", message, requestId, body, result, receipt);
    }
}
