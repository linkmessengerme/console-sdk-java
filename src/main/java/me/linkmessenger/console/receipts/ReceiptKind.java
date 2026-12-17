package me.linkmessenger.console.receipts;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * Kind of a receipt.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class ReceiptKind extends WireEnum {
    /** Not set; rejected by {@code create}. */
    public static final ReceiptKind UNSPECIFIED = new ReceiptKind("RECEIPT_KIND_UNSPECIFIED");
    /** A paid sale. */
    public static final ReceiptKind SALE = new ReceiptKind("RECEIPT_KIND_SALE");
    /** A refund of an earlier receipt. */
    public static final ReceiptKind REFUND = new ReceiptKind("RECEIPT_KIND_REFUND");
    /** An invoice to be paid later. */
    public static final ReceiptKind INVOICE = new ReceiptKind("RECEIPT_KIND_INVOICE");

    private static final Map<String, ReceiptKind> KNOWN = index(UNSPECIFIED, SALE, REFUND, INVOICE);

    private ReceiptKind(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static ReceiptKind of(String value) {
        ReceiptKind known = KNOWN.get(value);
        return known != null ? known : new ReceiptKind(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<ReceiptKind> values() {
        return valuesOf(KNOWN);
    }

    /**
     * Whether this value is one of the constants known to this SDK version.
     *
     * @return {@code true} for a known constant
     */
    public boolean isKnown() {
        return KNOWN.containsKey(value());
    }
}
