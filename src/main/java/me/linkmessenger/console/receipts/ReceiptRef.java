package me.linkmessenger.console.receipts;

import java.time.Instant;

/**
 * The short view of a receipt returned by write calls.
 *
 * @param id the Link receipt id, never empty
 * @param number the receipt number
 * @param kind the kind
 * @param state {@code paid}, {@code awaiting}, {@code cancelled}, {@code expired}, {@code declined} or
 *     {@code refunded}
 * @param revision the revision
 * @param deliveryStatus {@code pending}, {@code awaiting_consent}, {@code queued}, {@code sent},
 *     {@code delivered}, {@code read} or {@code failed}
 * @param verifyUrl the public verification URL; empty for test receipts
 * @param issuedAt the issue time, or {@code null}
 */
public record ReceiptRef(String id, String number, ReceiptKind kind, String state, long revision,
        String deliveryStatus, String verifyUrl, Instant issuedAt) {
}
