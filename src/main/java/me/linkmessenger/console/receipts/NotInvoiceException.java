package me.linkmessenger.console.receipts;

/** Mark paid or cancel (422): the receipt is not an invoice. Short code {@code NOT_INVOICE}. */
public class NotInvoiceException extends ReceiptResultException {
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
    public NotInvoiceException(int statusCode, String message, String requestId, byte[] body, String result,
            ReceiptRef receipt) {
        super(statusCode, "NOT_INVOICE", message, requestId, body, result, receipt);
    }
}
