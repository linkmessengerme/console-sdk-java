package me.linkmessenger.console.receipts;

/**
 * Create (429): the recipient limit is reached. Not retried by the SDK; try again later with the same idempotency key.
 * Short code {@code RECIPIENT_LIMIT}.
 */
public class RecipientLimitException extends ReceiptResultException {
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
    public RecipientLimitException(int statusCode, String message, String requestId, byte[] body, String result,
            ReceiptRef receipt) {
        super(statusCode, "RECIPIENT_LIMIT", message, requestId, body, result, receipt);
    }
}
