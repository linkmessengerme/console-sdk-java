package me.linkmessenger.console.receipts;

/** Mark paid or cancel (404): the receipt was not found. Short code {@code NOT_FOUND}. */
public class ReceiptNotFoundException extends ReceiptResultException {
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
    public ReceiptNotFoundException(int statusCode, String message, String requestId, byte[] body, String result,
            ReceiptRef receipt) {
        super(statusCode, "NOT_FOUND", message, requestId, body, result, receipt);
    }
}
