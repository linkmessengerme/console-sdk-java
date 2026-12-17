package me.linkmessenger.console.receipts;

/**
 * How a receipt is or was paid.
 *
 * @param method the payment method
 * @param label a display label, for example {@code Visa 6411}; {@code null} or empty for none
 */
public record PaymentInfo(PaymentMethod method, String label) {
}
