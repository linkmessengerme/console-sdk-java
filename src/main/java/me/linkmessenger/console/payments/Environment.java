package me.linkmessenger.console.payments;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * Payment environment of an order.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class Environment extends WireEnum {
    /** Not set. */
    public static final Environment UNSPECIFIED = new Environment("ENVIRONMENT_UNSPECIFIED");
    /** Test environment. */
    public static final Environment TEST = new Environment("ENVIRONMENT_TEST");
    /** Live environment. */
    public static final Environment LIVE = new Environment("ENVIRONMENT_LIVE");

    private static final Map<String, Environment> KNOWN = index(UNSPECIFIED, TEST, LIVE);

    private Environment(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static Environment of(String value) {
        Environment known = KNOWN.get(value);
        return known != null ? known : new Environment(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<Environment> values() {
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
