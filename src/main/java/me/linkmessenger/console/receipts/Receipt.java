package me.linkmessenger.console.receipts;

import java.time.Instant;
import java.util.List;

/**
 * The merchant's read view of a receipt. It never contains the recipient phone.
 *
 * @param id the Link receipt id, never empty
 * @param externalId your id of the receipt
 * @param number the receipt number
 * @param kind the kind
 * @param state the state, see {@link ReceiptRef#state()}
 * @param revision the revision
 * @param deliveryStatus the delivery status, see {@link ReceiptRef#deliveryStatus()}
 * @param deliveryError why delivery failed (for example {@code PRICE_NOT_SET}); empty otherwise
 * @param verifyUrl the public verification URL; empty for test receipts
 * @param issuedAt the issue time, or {@code null}
 * @param currency the currency
 * @param total the total in minor units
 * @param refundedTotal the refunded amount in minor units
 * @param dueAt the invoice due time, or {@code null}
 * @param paidAt the payment time, or {@code null}
 * @param lines the lines, never {@code null}
 */
public record Receipt(String id, String externalId, String number, ReceiptKind kind, String state, long revision,
        String deliveryStatus, String deliveryError, String verifyUrl, Instant issuedAt, String currency, long total,
        long refundedTotal, Instant dueAt, Instant paidAt, List<Line> lines) {
    /**
     * Makes the lines unmodifiable.
     *
     * @param id the id
     * @param externalId the external id
     * @param number the number
     * @param kind the kind
     * @param state the state
     * @param revision the revision
     * @param deliveryStatus the delivery status
     * @param deliveryError the delivery error
     * @param verifyUrl the verification URL
     * @param issuedAt the issue time
     * @param currency the currency
     * @param total the total
     * @param refundedTotal the refunded total
     * @param dueAt the due time
     * @param paidAt the payment time
     * @param lines the lines
     */
    public Receipt {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
