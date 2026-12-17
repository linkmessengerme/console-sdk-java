package me.linkmessenger.console.receipts;

import me.linkmessenger.console.ApiException;

/**
 * A domain refusal of a receipts write call: a non-2xx answer carrying a {@code result} code.
 *
 * <p>{@link #getCode()} is the short code (for example {@code RECIPIENT_NOT_FOUND}) and {@link #getResult()} the
 * full wire code. Each known short code has its own subclass, such as {@link RecipientNotFoundException}; an
 * unknown code is this base class. A refusal is final: the SDK never retries it, even with HTTP 429 or 503; try
 * again later with the same idempotency key.
 */
public class ReceiptResultException extends ApiException {
    private static final long serialVersionUID = 1L;

    /** The full wire result code. */
    private final String result;
    private final transient ReceiptRef receipt;

    /**
     * Creates the exception. Normally only the SDK creates it.
     *
     * @param statusCode the HTTP status
     * @param shortCode the short code, for example {@code RECIPIENT_NOT_FOUND}
     * @param message the description
     * @param requestId the request id, or {@code null}
     * @param body the raw response body
     * @param result the full wire code
     * @param receipt the receipt attached to the refusal, or {@code null}
     */
    public ReceiptResultException(int statusCode, String shortCode, String message, String requestId, byte[] body,
            String result, ReceiptRef receipt) {
        super(statusCode, shortCode, message, null, requestId, body);
        this.result = result;
        this.receipt = receipt;
    }

    /**
     * Returns the full wire code.
     *
     * @return for example {@code CREATE_RECEIPT_RESULT_CODE_RECIPIENT_NOT_FOUND}
     */
    public String getResult() {
        return result;
    }

    /**
     * Returns the receipt the service attached to the refusal.
     *
     * @return the receipt, or {@code null}
     */
    public ReceiptRef getReceipt() {
        return receipt;
    }
}
