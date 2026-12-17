package me.linkmessenger.console.payments;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * Business result of {@code cancelOrder}. Cancellation is not a refund.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class CancelOrderResultCode extends WireEnum {
    /** Not set; never a valid answer. */
    public static final CancelOrderResultCode UNSPECIFIED =
        new CancelOrderResultCode("CANCEL_ORDER_RESULT_CODE_UNSPECIFIED");
    /** The order was cancelled. */
    public static final CancelOrderResultCode OK = new CancelOrderResultCode("CANCEL_ORDER_RESULT_CODE_OK");
    /** The order had already expired. */
    public static final CancelOrderResultCode ORDER_EXPIRED =
        new CancelOrderResultCode("CANCEL_ORDER_RESULT_CODE_ORDER_EXPIRED");
    /** The order is paid and cannot be cancelled. */
    public static final CancelOrderResultCode ALREADY_PAID =
        new CancelOrderResultCode("CANCEL_ORDER_RESULT_CODE_ALREADY_PAID");
    /** The operation id was used with a different request; {@code order} may be absent. */
    public static final CancelOrderResultCode IDEMPOTENCY_CONFLICT =
        new CancelOrderResultCode("CANCEL_ORDER_RESULT_CODE_IDEMPOTENCY_CONFLICT");
    /** A payment attempt is in progress. */
    public static final CancelOrderResultCode ATTEMPT_IN_PROGRESS =
        new CancelOrderResultCode("CANCEL_ORDER_RESULT_CODE_ATTEMPT_IN_PROGRESS");
    /** The order was already cancelled. */
    public static final CancelOrderResultCode CANCELLED =
        new CancelOrderResultCode("CANCEL_ORDER_RESULT_CODE_CANCELLED");

    private static final Map<String, CancelOrderResultCode> KNOWN = index(
        UNSPECIFIED, OK, ORDER_EXPIRED, ALREADY_PAID, IDEMPOTENCY_CONFLICT, ATTEMPT_IN_PROGRESS, CANCELLED);

    private CancelOrderResultCode(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static CancelOrderResultCode of(String value) {
        CancelOrderResultCode known = KNOWN.get(value);
        return known != null ? known : new CancelOrderResultCode(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<CancelOrderResultCode> values() {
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
