package me.linkmessenger.console.payments;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * Fulfillment state of a merchant order.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class FulfillmentStatus extends WireEnum {
    /** Not set. */
    public static final FulfillmentStatus UNSPECIFIED = new FulfillmentStatus("FULFILLMENT_STATUS_UNSPECIFIED");
    /** No fulfillment recorded. */
    public static final FulfillmentStatus NOT_REQUESTED = new FulfillmentStatus("FULFILLMENT_STATUS_NOT_REQUESTED");
    /** Fulfillment pending. */
    public static final FulfillmentStatus PENDING = new FulfillmentStatus("FULFILLMENT_STATUS_PENDING");
    /** Fulfillment recorded. */
    public static final FulfillmentStatus FULFILLED = new FulfillmentStatus("FULFILLMENT_STATUS_FULFILLED");

    private static final Map<String, FulfillmentStatus> KNOWN = index(UNSPECIFIED, NOT_REQUESTED, PENDING, FULFILLED);

    private FulfillmentStatus(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static FulfillmentStatus of(String value) {
        FulfillmentStatus known = KNOWN.get(value);
        return known != null ? known : new FulfillmentStatus(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<FulfillmentStatus> values() {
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
