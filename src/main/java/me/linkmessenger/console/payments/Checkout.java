package me.linkmessenger.console.payments;

/**
 * The checkout of a created order, handed to the Link host for native payment.
 *
 * @param order the order, never {@code null} when returned by {@code createOrder}
 * @param checkoutSessionId the checkout session id, never empty when returned by {@code createOrder}
 * @param methodAvailable whether the payment method is available now
 */
public record Checkout(Order order, String checkoutSessionId, boolean methodAvailable) {
}
