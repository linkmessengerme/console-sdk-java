package me.linkmessenger.console.receipts;

/**
 * One receipt line.
 *
 * @param name the item name
 * @param pack the package description, for example {@code 100 g}; {@code null} or empty for none
 * @param qty the quantity
 * @param unitPrice the unit price in minor units
 * @param amount the line amount in minor units
 */
public record Line(String name, String pack, double qty, long unitPrice, long amount) {
}
