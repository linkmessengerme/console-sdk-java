package me.linkmessenger.console.payments;

import java.util.List;
import java.util.Map;
import me.linkmessenger.console.WireEnum;

/**
 * Kind of a purchased product.
 *
 * <p>An open enumeration: {@link #of(String)} keeps values this SDK version does not know.
 */
public final class ProductKind extends WireEnum {
    /** Not set. */
    public static final ProductKind UNSPECIFIED = new ProductKind("PRODUCT_KIND_UNSPECIFIED");
    /** Can be bought repeatedly, for example coins. */
    public static final ProductKind CONSUMABLE = new ProductKind("PRODUCT_KIND_CONSUMABLE");
    /** Bought once, for example an unlock. */
    public static final ProductKind NON_CONSUMABLE = new ProductKind("PRODUCT_KIND_NON_CONSUMABLE");

    private static final Map<String, ProductKind> KNOWN = index(UNSPECIFIED, CONSUMABLE, NON_CONSUMABLE);

    private ProductKind(String value) {
        super(value);
    }

    /**
     * Returns the constant for a wire value, or a new value for one this SDK version does not know.
     *
     * @param value the wire string
     * @return the value
     */
    public static ProductKind of(String value) {
        ProductKind known = KNOWN.get(value);
        return known != null ? known : new ProductKind(value);
    }

    /**
     * Returns the values known to this SDK version.
     *
     * @return the known constants in declaration order
     */
    public static List<ProductKind> values() {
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
