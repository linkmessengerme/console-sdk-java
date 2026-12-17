package me.linkmessenger.console.payments;

/**
 * Reads an order by your merchant reference. Immutable; create with {@link #builder()}.
 */
public final class GetOrderByMerchantReferenceRequest {
    private final String appId;
    private final String merchantOrderId;

    private GetOrderByMerchantReferenceRequest(Builder b) {
        this.appId = b.appId;
        this.merchantOrderId = b.merchantOrderId;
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
        b.merchantOrderId = merchantOrderId;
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
     * Returns your order reference.
     *
     * @return the value, or {@code null} when not set
     */
    public String getMerchantOrderId() {
        return merchantOrderId;
    }

    /** Builds {@link GetOrderByMerchantReferenceRequest}. Not thread-safe. */
    public static final class Builder {
        private String appId;
        private String merchantOrderId;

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
         * Sets your order reference.
         *
         * @param merchantOrderId the value
         * @return this builder
         */
        public Builder merchantOrderId(String merchantOrderId) {
            this.merchantOrderId = merchantOrderId;
            return this;
        }

        /**
         * Builds the request. Values are validated when it is sent.
         *
         * @return the request
         */
        public GetOrderByMerchantReferenceRequest build() {
            return new GetOrderByMerchantReferenceRequest(this);
        }
    }
}
