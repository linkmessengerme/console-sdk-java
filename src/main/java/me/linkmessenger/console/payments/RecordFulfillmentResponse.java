package me.linkmessenger.console.payments;

/**
 * The answer of {@code recordFulfillment}.
 *
 * @param result the business result, never {@code UNSPECIFIED}
 * @param order the order; {@code null} only for {@code IDEMPOTENCY_CONFLICT}
 */
public record RecordFulfillmentResponse(RecordFulfillmentResultCode result, Order order) {
}
