package me.linkmessenger.console.receipts;

/**
 * Create (403): sending receipts by phone is not allowed for this merchant. Short code {@code PHONE_SEND_NOT_ALLOWED}.
 */
public class PhoneSendNotAllowedException extends ReceiptResultException {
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
    public PhoneSendNotAllowedException(int statusCode, String message, String requestId, byte[] body, String result,
            ReceiptRef receipt) {
        super(statusCode, "PHONE_SEND_NOT_ALLOWED", message, requestId, body, result, receipt);
    }
}
