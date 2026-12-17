package me.linkmessenger.console.receipts;

/** Mark paid or cancel (409): the invoice is closed. Short code {@code INVOICE_CLOSED}. */
public class InvoiceClosedException extends ReceiptResultException {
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
    public InvoiceClosedException(int statusCode, String message, String requestId, byte[] body, String result,
            ReceiptRef receipt) {
        super(statusCode, "INVOICE_CLOSED", message, requestId, body, result, receipt);
    }
}
