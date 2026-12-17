package me.linkmessenger.console.payments;

import java.util.Map;
import java.util.regex.Pattern;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.ValidationException;
import me.linkmessenger.console.internal.RequestOptions;
import me.linkmessenger.console.internal.Transport;

/**
 * Mini Apps merchant payments ({@code /sdk/v1/miniapps/payments/orders}, scope {@code payments}). Obtain it from
 * {@code LinkClient.payments()}.
 *
 * <p>All methods POST ProtoJSON and are retried on transient failures with an unchanged body; mutations are
 * idempotent through their {@code operation_id}, so no {@code Idempotency-Key} header is sent. Business results
 * (refusals) are returned, never thrown or retried. Native checkout, OTP confirmation and the item grant itself
 * are not part of this API.
 */
public final class PaymentsService {
    private static final String BASE = "/sdk/v1/miniapps/payments/orders";
    private static final Pattern UUID = Pattern.compile(
        "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");
    private static final String ZERO_UUID = "00000000-0000-0000-0000-000000000000";

    private final Transport transport;

    /**
     * Internal: use {@code LinkClient.payments()}.
     *
     * @param transport the {@code payments} scope transport
     */
    public PaymentsService(Transport transport) {
        this.transport = transport;
    }

    /**
     * Snapshots a backend-priced purchase. Persist the request and its operation id before sending; after an
     * uncertain result retry it unchanged. A returned response does not imply success: inspect its result.
     *
     * @param request the request
     * @return the business result and, for {@code OK}, the checkout
     * @throws ValidationException when the operation id, product or payment is invalid (before any I/O)
     * @throws InvalidResponseException when the answer violates the contract
     * @throws ApiException for non-2xx answers
     */
    public CreateOrderResponse createOrder(CreateOrderRequest request) {
        require(request);
        if (!validOperation(request.getOperationId()) || request.getProduct() == null || request.getPayment() == null
                || request.getProduct().version() <= 0 || request.getPayment().amountMinor() <= 0) {
            throw invalidRequest();
        }
        Map<?, ?> m = post("", PaymentsCodec.createOrder(request));
        CreateOrderResultCode result = CreateOrderResultCode.of(
            PaymentsCodec.enumValue(m, "result", CreateOrderResultCode.UNSPECIFIED.value()));
        Checkout checkout = PaymentsCodec.checkout(PaymentsCodec.WIRE.optObject(m, "checkout"));
        if (result.equals(CreateOrderResultCode.UNSPECIFIED) || (result.equals(CreateOrderResultCode.OK)
                && (checkout == null || checkout.order() == null || checkout.checkoutSessionId().isEmpty()))) {
            throw PaymentsCodec.WIRE.invalid(null);
        }
        return new CreateOrderResponse(result, checkout);
    }

    /**
     * Reads an order by its Link id.
     *
     * @param request the request
     * @return the order
     * @throws InvalidResponseException when the answer has no order
     * @throws ApiException for non-2xx answers; a missing order is HTTP 404
     */
    public GetOrderResponse getOrder(GetOrderRequest request) {
        require(request);
        return new GetOrderResponse(requireOrder(post("/get", PaymentsCodec.getOrder(request))));
    }

    /**
     * Reads an order by your merchant reference.
     *
     * @param request the request
     * @return the order
     * @throws InvalidResponseException when the answer has no order
     * @throws ApiException for non-2xx answers; a missing order is HTTP 404
     */
    public GetOrderByMerchantReferenceResponse getOrderByMerchantReference(
            GetOrderByMerchantReferenceRequest request) {
        require(request);
        Map<?, ?> m = post("/by-merchant-reference", PaymentsCodec.getOrderByMerchantReference(request));
        return new GetOrderByMerchantReferenceResponse(requireOrder(m));
    }

    /**
     * Cancels an unpaid order. This is not a refund: inspect the result, including {@code ALREADY_PAID} and
     * {@code ATTEMPT_IN_PROGRESS}.
     *
     * @param request the request
     * @return the business result and the order
     * @throws ValidationException when the operation id is invalid (before any I/O)
     * @throws InvalidResponseException when the answer violates the contract
     * @throws ApiException for non-2xx answers
     */
    public CancelOrderResponse cancelOrder(CancelOrderRequest request) {
        require(request);
        if (!validOperation(request.getOperationId())) {
            throw invalidRequest();
        }
        Map<?, ?> m = post("/cancel", PaymentsCodec.cancelOrder(request));
        CancelOrderResultCode result = CancelOrderResultCode.of(
            PaymentsCodec.enumValue(m, "result", CancelOrderResultCode.UNSPECIFIED.value()));
        Order order = PaymentsCodec.order(PaymentsCodec.WIRE.optObject(m, "order"));
        if (result.equals(CancelOrderResultCode.UNSPECIFIED)
                || (!result.equals(CancelOrderResultCode.IDEMPOTENCY_CONFLICT) && order == null)) {
            throw PaymentsCodec.WIRE.invalid(null);
        }
        return new CancelOrderResponse(result, order);
    }

    /**
     * Records a grant already committed with a durable receipt in your database after observing {@code PAID}.
     * It does not grant the item itself. On a conflict, reconcile instead of granting again.
     *
     * @param request the request
     * @return the business result and the order
     * @throws ValidationException when the operation id or product version is invalid (before any I/O)
     * @throws InvalidResponseException when the answer violates the contract
     * @throws ApiException for non-2xx answers
     */
    public RecordFulfillmentResponse recordFulfillment(RecordFulfillmentRequest request) {
        require(request);
        if (!validOperation(request.getOperationId()) || request.getProductVersion() <= 0) {
            throw invalidRequest();
        }
        Map<?, ?> m = post("/fulfillment", PaymentsCodec.recordFulfillment(request));
        RecordFulfillmentResultCode result = RecordFulfillmentResultCode.of(
            PaymentsCodec.enumValue(m, "result", RecordFulfillmentResultCode.UNSPECIFIED.value()));
        Order order = PaymentsCodec.order(PaymentsCodec.WIRE.optObject(m, "order"));
        if (result.equals(RecordFulfillmentResultCode.UNSPECIFIED)
                || (!result.equals(RecordFulfillmentResultCode.IDEMPOTENCY_CONFLICT) && order == null)) {
            throw PaymentsCodec.WIRE.invalid(null);
        }
        return new RecordFulfillmentResponse(result, order);
    }

    private Map<?, ?> post(String suffix, Map<String, Object> body) {
        Object tree = transport.postJson(BASE + suffix, body, RequestOptions.retrySafeCall());
        return tree == null ? Map.of() : PaymentsCodec.WIRE.object(tree);
    }

    private static Order requireOrder(Map<?, ?> m) {
        Order order = PaymentsCodec.order(PaymentsCodec.WIRE.optObject(m, "order"));
        if (order == null) {
            throw PaymentsCodec.WIRE.invalid(null);
        }
        return order;
    }

    private static void require(Object request) {
        if (request == null) {
            throw new ValidationException("request is required");
        }
    }

    private static boolean validOperation(String id) {
        return id != null && UUID.matcher(id).matches() && !ZERO_UUID.equals(id);
    }

    private static ValidationException invalidRequest() {
        return new ValidationException("invalid payment request");
    }
}
