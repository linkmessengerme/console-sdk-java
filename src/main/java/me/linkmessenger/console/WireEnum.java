package me.linkmessenger.console;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * An open enumeration of API wire strings, such as {@code ORDER_STATUS_PAID}.
 *
 * <p>Known values are constants of the subclass; a value this SDK version does not know is kept as-is instead of
 * failing, so newer API answers never break older SDKs. Compare with {@code equals} (or Kotlin {@code ==} and
 * {@code when}); {@link #value()} returns the exact wire string.
 */
public abstract class WireEnum {
    private final String value;

    /**
     * Creates a value.
     *
     * @param value the exact wire string
     */
    protected WireEnum(String value) {
        this.value = Objects.requireNonNull(value, "value");
    }

    /**
     * Builds the lookup table of the known constants of a subclass.
     *
     * @param <T> the subclass
     * @param known the known constants
     * @return an unmodifiable map from wire string to constant
     */
    @SafeVarargs
    protected static <T extends WireEnum> Map<String, T> index(T... known) {
        Map<String, T> map = new LinkedHashMap<>();
        for (T item : known) {
            map.put(item.value(), item);
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * Returns the known constants of a lookup table in declaration order.
     *
     * @param <T> the subclass
     * @param table the table built by {@link #index}
     * @return an unmodifiable list
     */
    protected static <T extends WireEnum> List<T> valuesOf(Map<String, T> table) {
        return List.copyOf(table.values());
    }

    /**
     * Returns the exact wire string.
     *
     * @return the wire value, never {@code null}
     */
    public final String value() {
        return value;
    }

    @Override
    public final boolean equals(Object other) {
        return other != null && other.getClass() == getClass() && ((WireEnum) other).value.equals(value);
    }

    @Override
    public final int hashCode() {
        return getClass().getName().hashCode() * 31 + value.hashCode();
    }

    @Override
    public final String toString() {
        return value;
    }
}
