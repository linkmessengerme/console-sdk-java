package me.linkmessenger.console.payments;

/**
 * Creates a backend-priced order. Persist the whole request, including its operation id, before sending it;
 * after an uncertain result retry it unchanged. Immutable; create with {@link #builder()}.
 *
 * <pre>{@code
 * CreateOrderRequest request = CreateOrderRequest.builder()
 *     .appId(appId)
 *     .operationId(savedOperationId)
 *     .merchantOrderId("order-1001")
 *     .buyerSub(verifiedBuyerSub)
 *     .product(new ProductSnapshot("coins-100", 1, "100 coins", ProductKind.CONSUMABLE))
 *     .payment(new PaymentTerms(1250, currency, method))
 *     .testOutcome(TestOutcome.SUCCESS)
 *     .build();
 * }</pre>
 */
public final class CreateOrderRequest {
    private final String appId;
    private final String operationId;
    private final String merchantOrderId;
    private final String buyerSub;
    private final ProductSnapshot product;
    private final PaymentTerms payment;
    private final TestOutcome testOutcome;

    private CreateOrderRequest(Builder b) {
        this.appId = b.appId;
        this.operationId = b.operationId;
        this.merchantOrderId = b.merchantOrderId;
        this.buyerSub = b.buyerSub;
        this.product = b.product;
        this.payment = b.payment;
        this.testOutcome = b.testOutcome;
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
        b.operationId = operationId;
        b.merchantOrderId = merchantOrderId;
        b.buyerSub = buyerSub;
        b.product = product;
        b.payment = payment;
        b.testOutcome = testOutcome;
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
     * Returns the persisted operation id: a lowercase UUID, not all zeros. Required.
     *
     * @return the value, or {@code null} when not set
     */
    public String getOperationId() {
        return operationId;
    }

    /**
     * Returns your order reference.
     *
     * @return the value, or {@code null} when not set
     */
    public String getMerchantOrderId() {
        return merchantOrderId;
    }

    /**
     * Returns the buyer subject from your verified Mini App session.
     *
     * @return the value, or {@code null} when not set
     */
    public String getBuyerSub() {
        return buyerSub;
    }

    /**
     * Returns the product snapshot; its version must be positive. Required.
     *
     * @return the value, or {@code null} when not set
     */
    public ProductSnapshot getProduct() {
        return product;
    }

    /**
     * Returns the price; the amount must be positive. Required.
     *
     * @return the value, or {@code null} when not set
     */
    public PaymentTerms getPayment() {
        return payment;
    }

    /**
     * Returns the simulated Test outcome; leave unset for Live.
     *
     * @return the value, or {@code null} when not set
     */
    public TestOutcome getTestOutcome() {
        return testOutcome;
    }

    /** Builds {@link CreateOrderRequest}. Not thread-safe. */
    public static final class Builder {
        private String appId;
        private String operationId;
        private String merchantOrderId;
        private String buyerSub;
        private ProductSnapshot product;
        private PaymentTerms payment;
        private TestOutcome testOutcome;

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
         * Sets the buyer subject from your verified Mini App session.
         *
         * @param buyerSub the value
         * @return this builder
         */
        public Builder buyerSub(String buyerSub) {
            this.buyerSub = buyerSub;
            return this;
        }

        /**
         * Sets the product snapshot; its version must be positive. Required.
         *
         * @param product the value
         * @return this builder
         */
        public Builder product(ProductSnapshot product) {
            this.product = product;
            return this;
        }

        /**
         * Sets the price; the amount must be positive. Required.
         *
         * @param payment the value
         * @return this builder
         */
        public Builder payment(PaymentTerms payment) {
            this.payment = payment;
            return this;
        }

        /**
         * Sets the simulated Test outcome; leave unset for Live.
         *
         * @param testOutcome the value
         * @return this builder
         */
        public Builder testOutcome(TestOutcome testOutcome) {
            this.testOutcome = testOutcome;
            return this;
        }

        /**
         * Builds the request. Values are validated when it is sent.
         *
         * @return the request
         */
        public CreateOrderRequest build() {
            return new CreateOrderRequest(this);
        }
    }
}
