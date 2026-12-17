package me.linkmessenger.console.payments;

/**
 * Cancels an unpaid order (not a refund). Use a distinct persisted operation id. Immutable; create with
 * {@link #builder()}.
 */
public final class CancelOrderRequest {
    private final String appId;
    private final String orderId;
    private final String operationId;

    private CancelOrderRequest(Builder b) {
        this.appId = b.appId;
        this.orderId = b.orderId;
        this.operationId = b.operationId;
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

    /** Builds {@link CancelOrderRequest}. Not thread-safe. */
    public static final class Builder {
        private String appId;
        private String orderId;
        private String operationId;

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
         * Builds the request. Values are validated when it is sent.
         *
         * @return the request
         */
        public CancelOrderRequest build() {
            return new CancelOrderRequest(this);
        }
    }
}
