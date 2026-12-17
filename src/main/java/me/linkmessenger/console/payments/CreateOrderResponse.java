package me.linkmessenger.console.payments;

/**
 * The answer of {@code createOrder}. HTTP 200 means the request was processed, not that the purchase succeeded:
 * inspect {@code result}.
 *
 * @param result the business result, never {@code UNSPECIFIED}
 * @param checkout the checkout when {@code result} is {@code OK}; may be {@code null} for a refusal
 */
public record CreateOrderResponse(CreateOrderResultCode result, Checkout checkout) {
}
