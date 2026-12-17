package me.linkmessenger.console.payments;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * Simulated outcome of a Test order. Omit it (or use {@code UNSPECIFIED}) for Live.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class TestOutcome extends WireEnum {
    /** Not set. */
    public static final TestOutcome UNSPECIFIED = new TestOutcome("TEST_OUTCOME_UNSPECIFIED");
    /** The payment succeeds. */
    public static final TestOutcome SUCCESS = new TestOutcome("TEST_OUTCOME_SUCCESS");
    /** The payment fails with insufficient funds. */
    public static final TestOutcome INSUFFICIENT = new TestOutcome("TEST_OUTCOME_INSUFFICIENT");
    /** The payment completes later. */
    public static final TestOutcome DELAYED = new TestOutcome("TEST_OUTCOME_DELAYED");

    private static final Map<String, TestOutcome> KNOWN = index(UNSPECIFIED, SUCCESS, INSUFFICIENT, DELAYED);

    private TestOutcome(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static TestOutcome of(String value) {
        TestOutcome known = KNOWN.get(value);
        return known != null ? known : new TestOutcome(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<TestOutcome> values() {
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
