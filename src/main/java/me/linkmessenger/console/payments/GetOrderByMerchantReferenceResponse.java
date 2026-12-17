package me.linkmessenger.console.payments;

/**
 * The answer of {@code getOrderByMerchantReference}.
 *
 * @param order the order, never {@code null}
 */
public record GetOrderByMerchantReferenceResponse(Order order) {
}
