package me.linkmessenger.console.payments;

import java.util.LinkedHashMap;
import java.util.Map;
import me.linkmessenger.console.internal.Wire;

/** ProtoJSON mapping of the payments contract: snake_case names, int64 as decimal strings. */
final class PaymentsCodec {
    static final Wire WIRE = new Wire("invalid payments response");

    private PaymentsCodec() {
    }

    static Map<String, Object> createOrder(CreateOrderRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("app_id", str(r.getAppId()));
        m.put("operation_id", str(r.getOperationId()));
        m.put("merchant_order_id", str(r.getMerchantOrderId()));
        m.put("buyer_sub", str(r.getBuyerSub()));
        if (r.getProduct() != null) {
            m.put("product", product(r.getProduct()));
        }
        if (r.getPayment() != null) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("amount_minor", Long.toString(r.getPayment().amountMinor()));
            p.put("currency", str(r.getPayment().currency()));
            p.put("method", str(r.getPayment().method()));
            m.put("payment", p);
        }
        if (r.getTestOutcome() != null) {
            m.put("test_outcome", r.getTestOutcome().value());
        }
        return m;
    }

    static Map<String, Object> getOrder(GetOrderRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("app_id", str(r.getAppId()));
        m.put("order_id", str(r.getOrderId()));
        return m;
    }

    static Map<String, Object> getOrderByMerchantReference(GetOrderByMerchantReferenceRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("app_id", str(r.getAppId()));
        m.put("merchant_order_id", str(r.getMerchantOrderId()));
        return m;
    }

    static Map<String, Object> cancelOrder(CancelOrderRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("app_id", str(r.getAppId()));
        m.put("order_id", str(r.getOrderId()));
        m.put("operation_id", str(r.getOperationId()));
        return m;
    }

    static Map<String, Object> recordFulfillment(RecordFulfillmentRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("app_id", str(r.getAppId()));
        m.put("order_id", str(r.getOrderId()));
        m.put("operation_id", str(r.getOperationId()));
        m.put("receipt_id", str(r.getReceiptId()));
        m.put("sku", str(r.getSku()));
        m.put("product_version", Long.toString(r.getProductVersion()));
        m.put("buyer_sub", str(r.getBuyerSub()));
        return m;
    }

    private static Map<String, Object> product(ProductSnapshot p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sku", str(p.sku()));
        m.put("version", Long.toString(p.version()));
        m.put("name", str(p.name()));
        if (p.kind() != null) {
            m.put("kind", p.kind().value());
        }
        return m;
    }

    private static String str(String s) {
        return s == null ? "" : s;
    }

    static Order order(Map<?, ?> m) {
        if (m == null) {
            return null;
        }
        Map<?, ?> p = WIRE.optObject(m, "product");
        Map<?, ?> o = WIRE.optObject(m, "offer");
        return new Order(
            WIRE.string(m, "order_id"),
            WIRE.string(m, "app_id"),
            Environment.of(enumValue(m, "environment", Environment.UNSPECIFIED.value())),
            WIRE.string(m, "merchant_order_id"),
            WIRE.string(m, "buyer_sub"),
            p == null ? null : new ProductSnapshot(WIRE.string(p, "sku"), WIRE.int64(p, "version"),
                WIRE.string(p, "name"), ProductKind.of(enumValue(p, "kind", ProductKind.UNSPECIFIED.value()))),
            o == null ? null : new Offer(WIRE.string(o, "offer_id"), WIRE.int64(o, "version"),
                WIRE.int64(o, "amount_minor"), WIRE.string(o, "currency"), WIRE.string(o, "method")),
            OrderStatus.of(enumValue(m, "status", OrderStatus.UNSPECIFIED.value())),
            FulfillmentStatus.of(enumValue(m, "fulfillment_status", FulfillmentStatus.UNSPECIFIED.value())),
            WIRE.optTime(m, "created_at"),
            WIRE.optTime(m, "expires_at"),
            WIRE.int64(m, "revision"),
            WIRE.optTime(m, "paid_at"));
    }

    /** ProtoJSON omits zero enum values, so an absent enum is its {@code UNSPECIFIED} value. */
    static String enumValue(Map<?, ?> m, String key, String unspecified) {
        String value = WIRE.string(m, key);
        return value.isEmpty() ? unspecified : value;
    }

    static Checkout checkout(Map<?, ?> m) {
        if (m == null) {
            return null;
        }
        return new Checkout(order(WIRE.optObject(m, "order")), WIRE.string(m, "checkout_session_id"),
            WIRE.bool(m, "method_available"));
    }
}
