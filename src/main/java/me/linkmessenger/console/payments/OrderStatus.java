package me.linkmessenger.console.payments;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * Authoritative state of a merchant order.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class OrderStatus extends WireEnum {
    /** Not set. */
    public static final OrderStatus UNSPECIFIED = new OrderStatus("ORDER_STATUS_UNSPECIFIED");
    /** Created, not paid. */
    public static final OrderStatus OPEN = new OrderStatus("ORDER_STATUS_OPEN");
    /** A payment attempt is in progress. */
    public static final OrderStatus PROCESSING = new OrderStatus("ORDER_STATUS_PROCESSING");
    /** Paid: grant the item, then record the fulfillment. */
    public static final OrderStatus PAID = new OrderStatus("ORDER_STATUS_PAID");
    /** Cancelled. */
    public static final OrderStatus CANCELLED = new OrderStatus("ORDER_STATUS_CANCELLED");
    /** Expired unpaid. */
    public static final OrderStatus EXPIRED = new OrderStatus("ORDER_STATUS_EXPIRED");

    private static final Map<String, OrderStatus> KNOWN = index(
        UNSPECIFIED, OPEN, PROCESSING, PAID, CANCELLED, EXPIRED);

    private OrderStatus(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static OrderStatus of(String value) {
        OrderStatus known = KNOWN.get(value);
        return known != null ? known : new OrderStatus(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<OrderStatus> values() {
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
