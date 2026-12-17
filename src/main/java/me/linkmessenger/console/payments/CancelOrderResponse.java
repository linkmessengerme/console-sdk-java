package me.linkmessenger.console.payments;

/**
 * The answer of {@code cancelOrder}. Inspect {@code result}, including {@code ALREADY_PAID} and
 * {@code ATTEMPT_IN_PROGRESS}.
 *
 * @param result the business result, never {@code UNSPECIFIED}
 * @param order the order; {@code null} only for {@code IDEMPOTENCY_CONFLICT}
 */
public record CancelOrderResponse(CancelOrderResultCode result, Order order) {
}
