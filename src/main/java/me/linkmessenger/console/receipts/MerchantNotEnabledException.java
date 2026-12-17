package me.linkmessenger.console.receipts;

/** Create (403): the merchant is not enabled for receipts. Short code {@code MERCHANT_NOT_ENABLED}. */
public class MerchantNotEnabledException extends ReceiptResultException {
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
    public MerchantNotEnabledException(int statusCode, String message, String requestId, byte[] body, String result,
            ReceiptRef receipt) {
        super(statusCode, "MERCHANT_NOT_ENABLED", message, requestId, body, result, receipt);
    }
}
