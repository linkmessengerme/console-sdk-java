package me.linkmessenger.console.payments;

/**
 * The offer Link accepted for an order.
 *
 * @param offerId the offer id
 * @param version the offer version
 * @param amountMinor the amount in minor currency units
 * @param currency the currency
 * @param method the payment method
 */
public record Offer(String offerId, long version, long amountMinor, String currency, String method) {
}
