package me.linkmessenger.console.receipts;

import java.time.Instant;

/**
 * Marks an invoice paid. Set exactly one of the receipt id or the external id; an unset paid time means now.
 * Idempotent by state. Immutable; create with {@link #builder()}.
 */
public final class MarkInvoicePaidRequest {
    private final String receiptId;
    private final String externalId;
    private final PaymentInfo payment;
    private final Instant paidAt;

    private MarkInvoicePaidRequest(Builder b) {
        this.receiptId = b.receiptId;
        this.externalId = b.externalId;
        this.payment = b.payment;
        this.paidAt = b.paidAt;
    }

    /**
     * Starts building a request.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns a builder initialized with the values of this request.
     *
     * @return a new builder
     */
    public Builder toBuilder() {
        Builder b = new Builder();
        b.receiptId = receiptId;
        b.externalId = externalId;
        b.payment = payment;
        b.paidAt = paidAt;
        return b;
    }

    /**
     * Returns the Link receipt id.
     *
     * @return the value, or {@code null} when not set
     */
    public String getReceiptId() {
        return receiptId;
    }

    /**
     * Returns your id of the receipt.
     *
     * @return the value, or {@code null} when not set
     */
    public String getExternalId() {
        return externalId;
    }

    /**
     * Returns how the invoice was paid.
     *
     * @return the value, or {@code null} when not set
     */
    public PaymentInfo getPayment() {
        return payment;
    }

    /**
     * Returns the payment time.
     *
     * @return the value, or {@code null} when not set
     */
    public Instant getPaidAt() {
        return paidAt;
    }

    /** Builds {@link MarkInvoicePaidRequest}. Not thread-safe. */
    public static final class Builder {
        private String receiptId;
        private String externalId;
        private PaymentInfo payment;
        private Instant paidAt;

        Builder() {
        }

        /**
         * Sets the Link receipt id.
         *
         * @param receiptId the value
         * @return this builder
         */
        public Builder receiptId(String receiptId) {
            this.receiptId = receiptId;
            return this;
        }

        /**
         * Sets your id of the receipt.
         *
         * @param externalId the value
         * @return this builder
         */
        public Builder externalId(String externalId) {
            this.externalId = externalId;
            return this;
        }

        /**
         * Sets how the invoice was paid.
         *
         * @param payment the value
         * @return this builder
         */
        public Builder payment(PaymentInfo payment) {
            this.payment = payment;
            return this;
        }

        /**
         * Sets the payment time.
         *
         * @param paidAt the value
         * @return this builder
         */
        public Builder paidAt(Instant paidAt) {
            this.paidAt = paidAt;
            return this;
        }

        /**
         * Builds the request. Values are validated when it is sent.
         *
         * @return the request
         */
        public MarkInvoicePaidRequest build() {
            return new MarkInvoicePaidRequest(this);
        }
    }
}
