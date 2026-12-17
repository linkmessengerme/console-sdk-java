package me.linkmessenger.console.payments;

/**
 * The price of an order, computed by your backend (never taken from Mini App JavaScript).
 *
 * @param amountMinor a positive amount in minor currency units
 * @param currency the currency your Mini App is enabled for
 * @param method the payment method your Mini App is enabled for
 */
public record PaymentTerms(long amountMinor, String currency, String method) {
}
