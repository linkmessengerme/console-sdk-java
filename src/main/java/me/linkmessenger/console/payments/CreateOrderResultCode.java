package me.linkmessenger.console.payments;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * Business result of {@code createOrder}.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class CreateOrderResultCode extends WireEnum {
    /** Not set; never a valid answer. */
    public static final CreateOrderResultCode UNSPECIFIED =
        new CreateOrderResultCode("CREATE_ORDER_RESULT_CODE_UNSPECIFIED");
    /** The order was created; {@code checkout} is present. */
    public static final CreateOrderResultCode OK = new CreateOrderResultCode("CREATE_ORDER_RESULT_CODE_OK");
    /** The Mini App has no approved payment grant for this environment. */
    public static final CreateOrderResultCode PAYMENT_ACCESS_NOT_APPROVED =
        new CreateOrderResultCode("CREATE_ORDER_RESULT_CODE_PAYMENT_ACCESS_NOT_APPROVED");
    /** The payment grant was revoked. */
    public static final CreateOrderResultCode PAYMENT_ACCESS_REVOKED =
        new CreateOrderResultCode("CREATE_ORDER_RESULT_CODE_PAYMENT_ACCESS_REVOKED");
    /** The payment method is not available. */
    public static final CreateOrderResultCode METHOD_NOT_AVAILABLE =
        new CreateOrderResultCode("CREATE_ORDER_RESULT_CODE_METHOD_NOT_AVAILABLE");
    /** The operation id was used with a different request. */
    public static final CreateOrderResultCode IDEMPOTENCY_CONFLICT =
        new CreateOrderResultCode("CREATE_ORDER_RESULT_CODE_IDEMPOTENCY_CONFLICT");

    private static final Map<String, CreateOrderResultCode> KNOWN = index(
        UNSPECIFIED, OK, PAYMENT_ACCESS_NOT_APPROVED, PAYMENT_ACCESS_REVOKED, METHOD_NOT_AVAILABLE,
        IDEMPOTENCY_CONFLICT);

    private CreateOrderResultCode(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static CreateOrderResultCode of(String value) {
        CreateOrderResultCode known = KNOWN.get(value);
        return known != null ? known : new CreateOrderResultCode(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<CreateOrderResultCode> values() {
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
