package me.linkmessenger.console.receipts;

/** Receipt result codes as they appear on the wire (the {@code result} field). */
public final class ReceiptResultCodes {
    /** Create: success. */
    public static final String CREATE_OK = "CREATE_RECEIPT_RESULT_CODE_OK";
    /** Create: the key or external id was used with a different request. */
    public static final String CREATE_IDEMPOTENCY_CONFLICT = "CREATE_RECEIPT_RESULT_CODE_IDEMPOTENCY_CONFLICT";
    /** Create: the recipient is not a Link user. */
    public static final String CREATE_RECIPIENT_NOT_FOUND = "CREATE_RECEIPT_RESULT_CODE_RECIPIENT_NOT_FOUND";
    /** Create: the recipient limit is reached. */
    public static final String CREATE_RECIPIENT_LIMIT = "CREATE_RECEIPT_RESULT_CODE_RECIPIENT_LIMIT";
    /** Create: the merchant is not enabled for receipts. */
    public static final String CREATE_MERCHANT_NOT_ENABLED = "CREATE_RECEIPT_RESULT_CODE_MERCHANT_NOT_ENABLED";
    /** Create: sending by phone is not allowed for this merchant. */
    public static final String CREATE_PHONE_SEND_NOT_ALLOWED = "CREATE_RECEIPT_RESULT_CODE_PHONE_SEND_NOT_ALLOWED";
    /** Create: the Mini App is not in the project. */
    public static final String CREATE_MINIAPP_NOT_IN_PROJECT = "CREATE_RECEIPT_RESULT_CODE_MINIAPP_NOT_IN_PROJECT";
    /** Create: the totals do not add up. */
    public static final String CREATE_INVALID_TOTALS = "CREATE_RECEIPT_RESULT_CODE_INVALID_TOTALS";
    /** Create: the referenced receipt was not found. */
    public static final String CREATE_REF_NOT_FOUND = "CREATE_RECEIPT_RESULT_CODE_REF_NOT_FOUND";
    /** Create: the refund exceeds the receipt total. */
    public static final String CREATE_REFUND_EXCEEDS_TOTAL = "CREATE_RECEIPT_RESULT_CODE_REFUND_EXCEEDS_TOTAL";
    /** Create: the sender is not ready; retry later with the same key. */
    public static final String CREATE_SENDER_NOT_READY = "CREATE_RECEIPT_RESULT_CODE_SENDER_NOT_READY";
    /** Mark paid: success. */
    public static final String MARK_PAID_OK = "MARK_INVOICE_PAID_RESULT_CODE_OK";
    /** Mark paid: the receipt was not found. */
    public static final String MARK_PAID_NOT_FOUND = "MARK_INVOICE_PAID_RESULT_CODE_NOT_FOUND";
    /** Mark paid: the receipt is not an invoice. */
    public static final String MARK_PAID_NOT_INVOICE = "MARK_INVOICE_PAID_RESULT_CODE_NOT_INVOICE";
    /** Mark paid: the invoice is closed. */
    public static final String MARK_PAID_INVOICE_CLOSED = "MARK_INVOICE_PAID_RESULT_CODE_INVOICE_CLOSED";
    /** Cancel: success. */
    public static final String CANCEL_OK = "CANCEL_INVOICE_RESULT_CODE_OK";
    /** Cancel: the receipt was not found. */
    public static final String CANCEL_NOT_FOUND = "CANCEL_INVOICE_RESULT_CODE_NOT_FOUND";
    /** Cancel: the receipt is not an invoice. */
    public static final String CANCEL_NOT_INVOICE = "CANCEL_INVOICE_RESULT_CODE_NOT_INVOICE";
    /** Cancel: the invoice is closed. */
    public static final String CANCEL_INVOICE_CLOSED = "CANCEL_INVOICE_RESULT_CODE_INVOICE_CLOSED";

    private ReceiptResultCodes() {
    }
}
