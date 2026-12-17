package me.linkmessenger.console.payments;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * Business result of {@code recordFulfillment}.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class RecordFulfillmentResultCode extends WireEnum {
    /** Not set; never a valid answer. */
    public static final RecordFulfillmentResultCode UNSPECIFIED =
        new RecordFulfillmentResultCode("RECORD_FULFILLMENT_RESULT_CODE_UNSPECIFIED");
    /** The fulfillment was recorded. */
    public static final RecordFulfillmentResultCode OK =
        new RecordFulfillmentResultCode("RECORD_FULFILLMENT_RESULT_CODE_OK");
    /** The operation id was used with a different request; {@code order} may be absent. */
    public static final RecordFulfillmentResultCode IDEMPOTENCY_CONFLICT =
        new RecordFulfillmentResultCode("RECORD_FULFILLMENT_RESULT_CODE_IDEMPOTENCY_CONFLICT");
    /** A different fulfillment was already recorded; reconcile, do not grant again. */
    public static final RecordFulfillmentResultCode FULFILLMENT_CONFLICT =
        new RecordFulfillmentResultCode("RECORD_FULFILLMENT_RESULT_CODE_FULFILLMENT_CONFLICT");

    private static final Map<String, RecordFulfillmentResultCode> KNOWN = index(
        UNSPECIFIED, OK, IDEMPOTENCY_CONFLICT, FULFILLMENT_CONFLICT);

    private RecordFulfillmentResultCode(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static RecordFulfillmentResultCode of(String value) {
        RecordFulfillmentResultCode known = KNOWN.get(value);
        return known != null ? known : new RecordFulfillmentResultCode(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<RecordFulfillmentResultCode> values() {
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
