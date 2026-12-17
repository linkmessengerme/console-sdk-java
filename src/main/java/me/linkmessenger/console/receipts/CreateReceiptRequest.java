package me.linkmessenger.console.receipts;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Creates a receipt. For SALE and INVOICE set exactly one recipient: a phone (only for merchants allowed to
 * send by phone) or a Mini App subject; a REFUND goes to the recipient of the original receipt. Amounts are minor
 * units. The total is optional with lines (it must equal the sum of lines plus delivery fee minus discount) and
 * required without them. The currency and locale are required. Immutable; create with {@link #builder()}.
 *
 * <pre>{@code
 * CreateReceiptRequest request = CreateReceiptRequest.builder()
 *     .externalId("order-42")
 *     .kind(ReceiptKind.SALE)
 *     .phone("+15555550100")
 *     .currency("USD")
 *     .locale("en-US")
 *     .addLine(new Line("Green tea", null, 2, 450, 900))
 *     .build();
 * }</pre>
 */
public final class CreateReceiptRequest {
    private final String externalId;
    private final ReceiptKind kind;
    private final String phone;
    private final MiniappSubject miniappSubject;
    private final String number;
    private final String currency;
    private final String locale;
    private final List<Line> lines;
    private final long deliveryFee;
    private final long discount;
    private final PaymentInfo payment;
    private final String purpose;
    private final String refReceiptId;
    private final Instant dueAt;
    private final Long total;

    private CreateReceiptRequest(Builder b) {
        this.externalId = b.externalId;
        this.kind = b.kind;
        this.phone = b.phone;
        this.miniappSubject = b.miniappSubject;
        this.number = b.number;
        this.currency = b.currency;
        this.locale = b.locale;
        this.lines = List.copyOf(b.lines);
        this.deliveryFee = b.deliveryFee;
        this.discount = b.discount;
        this.payment = b.payment;
        this.purpose = b.purpose;
        this.refReceiptId = b.refReceiptId;
        this.dueAt = b.dueAt;
        this.total = b.total;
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
        b.externalId = externalId;
        b.kind = kind;
        b.phone = phone;
        b.miniappSubject = miniappSubject;
        b.number = number;
        b.currency = currency;
        b.locale = locale;
        b.lines.addAll(lines);
        b.deliveryFee = deliveryFee;
        b.discount = discount;
        b.payment = payment;
        b.purpose = purpose;
        b.refReceiptId = refReceiptId;
        b.dueAt = dueAt;
        b.total = total;
        return b;
    }

    /**
     * Returns your id of the receipt, unique per merchant.
     *
     * @return the value, or {@code null} when not set
     */
    public String getExternalId() {
        return externalId;
    }

    /**
     * Returns the receipt kind. Required.
     *
     * @return the value, or {@code null} when not set
     */
    public ReceiptKind getKind() {
        return kind;
    }

    /**
     * Returns the recipient phone in E.164 form.
     *
     * @return the value, or {@code null} when not set
     */
    public String getPhone() {
        return phone;
    }

    /**
     * Returns the recipient as a Mini App subject.
     *
     * @return the value, or {@code null} when not set
     */
    public MiniappSubject getMiniappSubject() {
        return miniappSubject;
    }

    /**
     * Returns your receipt number.
     *
     * @return the value, or {@code null} when not set
     */
    public String getNumber() {
        return number;
    }

    /**
     * Returns the currency: an ISO 4217 code in upper case, for example USD. Required.
     *
     * @return the value, or {@code null} when not set
     */
    public String getCurrency() {
        return currency;
    }

    /**
     * Returns the BCP 47 language tag of the receipt text, for example en-US. Required.
     *
     * @return the value, or {@code null} when not set
     */
    public String getLocale() {
        return locale;
    }

    /**
     * Returns the receipt lines.
     *
     * @return the value, never null
     */
    public List<Line> getLines() {
        return lines;
    }

    /**
     * Returns the delivery fee in minor units; 0 is omitted.
     *
     * @return the value
     */
    public long getDeliveryFee() {
        return deliveryFee;
    }

    /**
     * Returns the discount in minor units; 0 is omitted.
     *
     * @return the value
     */
    public long getDiscount() {
        return discount;
    }

    /**
     * Returns how the receipt is or was paid.
     *
     * @return the value, or {@code null} when not set
     */
    public PaymentInfo getPayment() {
        return payment;
    }

    /**
     * Returns the purpose text.
     *
     * @return the value, or {@code null} when not set
     */
    public String getPurpose() {
        return purpose;
    }

    /**
     * Returns the original receipt of a refund.
     *
     * @return the value, or {@code null} when not set
     */
    public String getRefReceiptId() {
        return refReceiptId;
    }

    /**
     * Returns the invoice due time.
     *
     * @return the value, or {@code null} when not set
     */
    public Instant getDueAt() {
        return dueAt;
    }

    /**
     * Returns the total in minor units.
     *
     * @return the value, or {@code null} when not set
     */
    public Long getTotal() {
        return total;
    }

    /** Builds {@link CreateReceiptRequest}. Not thread-safe. */
    public static final class Builder {
        private String externalId;
        private ReceiptKind kind;
        private String phone;
        private MiniappSubject miniappSubject;
        private String number;
        private String currency;
        private String locale;
        private final List<Line> lines = new ArrayList<>();
        private long deliveryFee;
        private long discount;
        private PaymentInfo payment;
        private String purpose;
        private String refReceiptId;
        private Instant dueAt;
        private Long total;

        Builder() {
        }

        /**
         * Sets your id of the receipt, unique per merchant.
         *
         * @param externalId the value
         * @return this builder
         */
        public Builder externalId(String externalId) {
            this.externalId = externalId;
            return this;
        }

        /**
         * Sets the receipt kind. Required.
         *
         * @param kind the value
         * @return this builder
         */
        public Builder kind(ReceiptKind kind) {
            this.kind = kind;
            return this;
        }

        /**
         * Sets the recipient phone in E.164 form.
         *
         * @param phone the value
         * @return this builder
         */
        public Builder phone(String phone) {
            this.phone = phone;
            return this;
        }

        /**
         * Sets the recipient as a Mini App subject.
         *
         * @param miniappSubject the value
         * @return this builder
         */
        public Builder miniappSubject(MiniappSubject miniappSubject) {
            this.miniappSubject = miniappSubject;
            return this;
        }

        /**
         * Sets your receipt number.
         *
         * @param number the value
         * @return this builder
         */
        public Builder number(String number) {
            this.number = number;
            return this;
        }

        /**
         * Sets the currency: an ISO 4217 code in upper case, for example USD. Required.
         *
         * @param currency the value
         * @return this builder
         */
        public Builder currency(String currency) {
            this.currency = currency;
            return this;
        }

        /**
         * Sets the BCP 47 language tag of the receipt text, for example en-US. Required.
         *
         * @param locale the value
         * @return this builder
         */
        public Builder locale(String locale) {
            this.locale = locale;
            return this;
        }

        /**
         * Sets the receipt lines.
         *
         * @param lines the values, or {@code null} for none
         * @return this builder
         */
        public Builder lines(List<Line> lines) {
            this.lines.clear();
            if (lines != null) {
                this.lines.addAll(lines);
            }
            return this;
        }

        /**
         * Adds one entry to the receipt lines.
         *
         * @param item the entry
         * @return this builder
         */
        public Builder addLine(Line item) {
            this.lines.add(item);
            return this;
        }

        /**
         * Sets the delivery fee in minor units; 0 is omitted.
         *
         * @param deliveryFee the value
         * @return this builder
         */
        public Builder deliveryFee(long deliveryFee) {
            this.deliveryFee = deliveryFee;
            return this;
        }

        /**
         * Sets the discount in minor units; 0 is omitted.
         *
         * @param discount the value
         * @return this builder
         */
        public Builder discount(long discount) {
            this.discount = discount;
            return this;
        }

        /**
         * Sets how the receipt is or was paid.
         *
         * @param payment the value
         * @return this builder
         */
        public Builder payment(PaymentInfo payment) {
            this.payment = payment;
            return this;
        }

        /**
         * Sets the purpose text.
         *
         * @param purpose the value
         * @return this builder
         */
        public Builder purpose(String purpose) {
            this.purpose = purpose;
            return this;
        }

        /**
         * Sets the original receipt of a refund.
         *
         * @param refReceiptId the value
         * @return this builder
         */
        public Builder refReceiptId(String refReceiptId) {
            this.refReceiptId = refReceiptId;
            return this;
        }

        /**
         * Sets the invoice due time.
         *
         * @param dueAt the value
         * @return this builder
         */
        public Builder dueAt(Instant dueAt) {
            this.dueAt = dueAt;
            return this;
        }

        /**
         * Sets the total in minor units.
         *
         * @param total the value
         * @return this builder
         */
        public Builder total(Long total) {
            this.total = total;
            return this;
        }

        /**
         * Builds the request. Values are validated when it is sent.
         *
         * @return the request
         */
        public CreateReceiptRequest build() {
            return new CreateReceiptRequest(this);
        }
    }
}
