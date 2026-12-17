package me.linkmessenger.console.receipts;

/** Create (422): the referenced receipt was not found. Short code {@code REF_NOT_FOUND}. */
public class RefNotFoundException extends ReceiptResultException {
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
    public RefNotFoundException(int statusCode, String message, String requestId, byte[] body, String result,
            ReceiptRef receipt) {
        super(statusCode, "REF_NOT_FOUND", message, requestId, body, result, receipt);
    }
}
