package me.linkmessenger.console.receipts;

/** Create (403): the Mini App is not in the project. Short code {@code MINIAPP_NOT_IN_PROJECT}. */
public class MiniappNotInProjectException extends ReceiptResultException {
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
    public MiniappNotInProjectException(int statusCode, String message, String requestId, byte[] body, String result,
            ReceiptRef receipt) {
        super(statusCode, "MINIAPP_NOT_IN_PROJECT", message, requestId, body, result, receipt);
    }
}
