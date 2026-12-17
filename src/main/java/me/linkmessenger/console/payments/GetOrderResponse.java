package me.linkmessenger.console.payments;

/**
 * The answer of {@code getOrder}.
 *
 * @param order the order, never {@code null}
 */
public record GetOrderResponse(Order order) {
}
