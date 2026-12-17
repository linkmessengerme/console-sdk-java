package me.linkmessenger.console.payments;

import java.time.Instant;

/**
 * A merchant order. Poll it for the authoritative state: a successful create or a UI callback is not proof of
 * payment.
 *
 * @param orderId the Link order id
 * @param appId the Mini App id
 * @param environment Test or Live
 * @param merchantOrderId your order reference
 * @param buyerSub the verified buyer subject
 * @param product the product snapshot, or {@code null}
 * @param offer the offer, or {@code null}
 * @param status the order status
 * @param fulfillmentStatus the fulfillment status
 * @param createdAt the creation time, or {@code null}
 * @param expiresAt the expiry time, or {@code null}
 * @param revision the order revision
 * @param paidAt the payment time, or {@code null} when not paid
 */
public record Order(String orderId, String appId, Environment environment, String merchantOrderId, String buyerSub,
        ProductSnapshot product, Offer offer, OrderStatus status, FulfillmentStatus fulfillmentStatus,
        Instant createdAt, Instant expiresAt, long revision, Instant paidAt) {
}
