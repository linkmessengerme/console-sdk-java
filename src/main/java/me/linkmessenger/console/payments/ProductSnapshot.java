package me.linkmessenger.console.payments;

/**
 * The product as priced by your backend at order time.
 *
 * @param sku your product SKU
 * @param version your product version, positive
 * @param name the display name
 * @param kind consumable or non-consumable
 */
public record ProductSnapshot(String sku, long version, String name, ProductKind kind) {
}
