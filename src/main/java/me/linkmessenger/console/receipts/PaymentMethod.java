package me.linkmessenger.console.receipts;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * How a receipt was or will be paid.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class PaymentMethod extends WireEnum {
    /** Not set. */
    public static final PaymentMethod UNSPECIFIED = new PaymentMethod("PAYMENT_METHOD_UNSPECIFIED");
    /** Cash to a courier. */
    public static final PaymentMethod CASH_COURIER = new PaymentMethod("PAYMENT_METHOD_CASH_COURIER");
    /** Card to a courier. */
    public static final PaymentMethod CARD_COURIER = new PaymentMethod("PAYMENT_METHOD_CARD_COURIER");
    /** Card online. */
    public static final PaymentMethod CARD_ONLINE = new PaymentMethod("PAYMENT_METHOD_CARD_ONLINE");
    /** Link balance. */
    public static final PaymentMethod LINK_BALANCE = new PaymentMethod("PAYMENT_METHOD_LINK_BALANCE");

    private static final Map<String, PaymentMethod> KNOWN = index(
        UNSPECIFIED, CASH_COURIER, CARD_COURIER, CARD_ONLINE, LINK_BALANCE);

    private PaymentMethod(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static PaymentMethod of(String value) {
        PaymentMethod known = KNOWN.get(value);
        return known != null ? known : new PaymentMethod(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<PaymentMethod> values() {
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
