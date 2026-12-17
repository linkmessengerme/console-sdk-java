package me.linkmessenger.console.payments;

/**
 * Reads an order by its Link id. Immutable; create with {@link #builder()}.
 */
public final class GetOrderRequest {
    private final String appId;
    private final String orderId;

    private GetOrderRequest(Builder b) {
        this.appId = b.appId;
        this.orderId = b.orderId;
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

    /** Builds {@link GetOrderRequest}. Not thread-safe. */
    public static final class Builder {
        private String appId;
        private String orderId;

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
         * Builds the request. Values are validated when it is sent.
         *
         * @return the request
         */
        public GetOrderRequest build() {
            return new GetOrderRequest(this);
        }
    }
}
