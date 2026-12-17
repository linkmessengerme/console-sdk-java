package me.linkmessenger.console.receipts;

/**
 * Cancels an invoice. Set exactly one of the receipt id or the external id. Idempotent by state. Immutable;
 * create with {@link #builder()}.
 */
public final class CancelInvoiceRequest {
    private final String receiptId;
    private final String externalId;
    private final String reason;

    private CancelInvoiceRequest(Builder b) {
        this.receiptId = b.receiptId;
        this.externalId = b.externalId;
        this.reason = b.reason;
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
        b.reason = reason;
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
     * Returns the cancellation reason.
     *
     * @return the value, or {@code null} when not set
     */
    public String getReason() {
        return reason;
    }

    /** Builds {@link CancelInvoiceRequest}. Not thread-safe. */
    public static final class Builder {
        private String receiptId;
        private String externalId;
        private String reason;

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
         * Sets the cancellation reason.
         *
         * @param reason the value
         * @return this builder
         */
        public Builder reason(String reason) {
            this.reason = reason;
            return this;
        }

        /**
         * Builds the request. Values are validated when it is sent.
         *
         * @return the request
         */
        public CancelInvoiceRequest build() {
            return new CancelInvoiceRequest(this);
        }
    }
}
