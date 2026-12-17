package me.linkmessenger.console.payments;

/**
 * Records a grant you already committed with a durable receipt after observing {@code PAID}. It does not
 * grant the item itself. Immutable; create with {@link #builder()}.
 */
public final class RecordFulfillmentRequest {
    private final String appId;
    private final String orderId;
    private final String operationId;
    private final String receiptId;
    private final String sku;
    private final long productVersion;
    private final String buyerSub;

    private RecordFulfillmentRequest(Builder b) {
        this.appId = b.appId;
        this.orderId = b.orderId;
        this.operationId = b.operationId;
        this.receiptId = b.receiptId;
        this.sku = b.sku;
        this.productVersion = b.productVersion;
        this.buyerSub = b.buyerSub;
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
        b.appId = appId;
        b.orderId = orderId;
        b.operationId = operationId;
        b.receiptId = receiptId;
        b.sku = sku;
        b.productVersion = productVersion;
        b.buyerSub = buyerSub;
        return b;
    }

    /**
     * Returns the Mini App id.
     *
     * @return the value, or {@code null} when not set
     */
    public String getAppId() {
        return appId;
    }

    /**
     * Returns the Link order id.
     *
     * @return the value, or {@code null} when not set
     */
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the persisted operation id: a lowercase UUID, not all zeros. Required.
     *
     * @return the value, or {@code null} when not set
     */
    public String getOperationId() {
        return operationId;
    }

    /**
     * Returns your durable receipt id of the grant.
     *
     * @return the value, or {@code null} when not set
     */
    public String getReceiptId() {
        return receiptId;
    }

    /**
     * Returns the SKU of the granted product.
     *
     * @return the value, or {@code null} when not set
     */
    public String getSku() {
        return sku;
    }

    /**
     * Returns the product version; must be positive.
     *
     * @return the value
     */
    public long getProductVersion() {
        return productVersion;
    }

    /**
     * Returns the buyer subject.
     *
     * @return the value, or {@code null} when not set
     */
    public String getBuyerSub() {
        return buyerSub;
    }

    /** Builds {@link RecordFulfillmentRequest}. Not thread-safe. */
    public static final class Builder {
        private String appId;
        private String orderId;
        private String operationId;
        private String receiptId;
        private String sku;
        private long productVersion;
        private String buyerSub;

        Builder() {
        }

        /**
         * Sets the Mini App id.
         *
         * @param appId the value
         * @return this builder
         */
        public Builder appId(String appId) {
            this.appId = appId;
            return this;
        }

        /**
         * Sets the Link order id.
         *
         * @param orderId the value
         * @return this builder
         */
        public Builder orderId(String orderId) {
            this.orderId = orderId;
            return this;
        }

        /**
         * Sets the persisted operation id: a lowercase UUID, not all zeros. Required.
         *
         * @param operationId the value
         * @return this builder
         */
        public Builder operationId(String operationId) {
            this.operationId = operationId;
            return this;
        }

        /**
         * Sets your durable receipt id of the grant.
         *
         * @param receiptId the value
         * @return this builder
         */
        public Builder receiptId(String receiptId) {
            this.receiptId = receiptId;
            return this;
        }

        /**
         * Sets the SKU of the granted product.
         *
         * @param sku the value
         * @return this builder
         */
        public Builder sku(String sku) {
            this.sku = sku;
            return this;
        }

        /**
         * Sets the product version; must be positive.
         *
         * @param productVersion the value
         * @return this builder
         */
        public Builder productVersion(long productVersion) {
            this.productVersion = productVersion;
            return this;
        }

        /**
         * Sets the buyer subject.
         *
         * @param buyerSub the value
         * @return this builder
         */
        public Builder buyerSub(String buyerSub) {
            this.buyerSub = buyerSub;
            return this;
        }

        /**
         * Builds the request. Values are validated when it is sent.
         *
         * @return the request
         */
        public RecordFulfillmentRequest build() {
            return new RecordFulfillmentRequest(this);
        }
    }
}
