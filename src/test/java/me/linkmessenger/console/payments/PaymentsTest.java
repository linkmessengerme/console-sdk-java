package me.linkmessenger.console.payments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.AuthenticationException;
import me.linkmessenger.console.FakeServer;
import me.linkmessenger.console.FakeServer.Response;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.LinkClient;
import me.linkmessenger.console.RateLimitException;
import me.linkmessenger.console.RetryConfig;
import me.linkmessenger.console.TestKeys;
import me.linkmessenger.console.TestSupport;
import me.linkmessenger.console.ValidationException;
import me.linkmessenger.console.internal.Json;
import me.linkmessenger.console.otp.SendOtpRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PaymentsTest {
    private static final Map<?, ?> FIXTURES = loadFixtures();
    private final FakeServer server = new FakeServer();
    private final TestKeys keys = TestKeys.generate();

    @AfterEach
    void close() {
        server.close();
    }

    private static Map<?, ?> loadFixtures() {
        try (InputStream in = PaymentsTest.class.getResourceAsStream("/fixtures/payments.json")) {
            return (Map<?, ?>) Json.parse(in.readAllBytes());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<?, ?> cases() {
        return (Map<?, ?>) FIXTURES.get("cases");
    }

    private static Map<?, ?> fixtureCase(String name) {
        return (Map<?, ?>) cases().get(name);
    }

    private static String s(Map<?, ?> m, String key) {
        return (String) m.get(key);
    }

    private static long l(Map<?, ?> m, String key) {
        return Long.parseLong((String) m.get(key));
    }

    private LinkClient client(RetryConfig retry) {
        return TestSupport.builder(keys, server.url()).retry(retry).build();
    }

    /** Builds the typed request from the fixture request and calls the method. */
    static Object call(LinkClient c, String name, Map<?, ?> q) {
        PaymentsService p = c.payments();
        switch (name) {
            case "CreateOrder": {
                Map<?, ?> product = (Map<?, ?>) q.get("product");
                Map<?, ?> payment = (Map<?, ?>) q.get("payment");
                return p.createOrder(CreateOrderRequest.builder().appId(s(q, "app_id"))
                    .operationId(s(q, "operation_id")).merchantOrderId(s(q, "merchant_order_id"))
                    .buyerSub(s(q, "buyer_sub"))
                    .product(new ProductSnapshot(s(product, "sku"), l(product, "version"), s(product, "name"),
                        ProductKind.of(s(product, "kind"))))
                    .payment(new PaymentTerms(l(payment, "amount_minor"), s(payment, "currency"), s(payment, "method")))
                    .testOutcome(TestOutcome.of(s(q, "test_outcome"))).build());
            }
            case "GetOrder":
                return p.getOrder(GetOrderRequest.builder().appId(s(q, "app_id")).orderId(s(q, "order_id")).build());
            case "GetOrderByMerchantReference":
                return p.getOrderByMerchantReference(GetOrderByMerchantReferenceRequest.builder()
                    .appId(s(q, "app_id")).merchantOrderId(s(q, "merchant_order_id")).build());
            case "CancelOrder":
                return p.cancelOrder(CancelOrderRequest.builder().appId(s(q, "app_id")).orderId(s(q, "order_id"))
                    .operationId(s(q, "operation_id")).build());
            case "RecordFulfillment":
                return p.recordFulfillment(RecordFulfillmentRequest.builder().appId(s(q, "app_id"))
                    .orderId(s(q, "order_id")).operationId(s(q, "operation_id")).receiptId(s(q, "receipt_id"))
                    .sku(s(q, "sku")).productVersion(l(q, "product_version")).buyerSub(s(q, "buyer_sub")).build());
            default:
                throw new AssertionError("unknown method " + name);
        }
    }

    private static Map<?, ?> request(String name) {
        return (Map<?, ?>) fixtureCase(name).get("request");
    }

    private void serveToken() {
        server.on("/oauth/v1/token", r -> {
            assertEquals("payments", r.form().get("scope"));
            return Response.json(200, "{\"access_token\":\"pay\",\"expires_in\":900}");
        });
    }

    @Test
    void contract() {
        for (Map.Entry<?, ?> entry : cases().entrySet()) {
            String name = (String) entry.getKey();
            Map<?, ?> tc = (Map<?, ?>) entry.getValue();
            try (FakeServer s = new FakeServer()) {
                s.on("/oauth/v1/token", r -> {
                    assertEquals("payments", r.form().get("scope"));
                    return Response.json(200, "{\"access_token\":\"pay\",\"expires_in\":900}");
                });
                s.on(s(tc, "path"), r -> Response.json(200, Json.write(tc.get("response"))));
                LinkClient c = TestSupport.builder(keys, s.url()).build();
                Object result = call(c, name, (Map<?, ?>) tc.get("request"));
                List<FakeServer.Request> sent = s.requests(s(tc, "path"));
                assertEquals(1, sent.size(), name);
                FakeServer.Request r = sent.get(0);
                assertEquals("POST", r.method());
                assertEquals("Bearer pay", r.header("Authorization"));
                assertEquals("application/json", r.header("Accept"));
                assertEquals("application/json", r.header("Content-Type"));
                assertNull(r.header("Idempotency-Key"), "payments use body-level operation ids");
                assertEquals(tc.get("request"), r.json(), name + " wire request");

                Order order;
                if (result instanceof CreateOrderResponse) {
                    CreateOrderResponse out = (CreateOrderResponse) result;
                    assertEquals(CreateOrderResultCode.OK, out.result());
                    assertFalse(out.checkout().methodAvailable(), "omitted bool must default to false");
                    assertFalse(out.checkout().checkoutSessionId().isEmpty());
                    order = out.checkout().order();
                } else if (result instanceof GetOrderResponse) {
                    order = ((GetOrderResponse) result).order();
                } else if (result instanceof GetOrderByMerchantReferenceResponse) {
                    order = ((GetOrderByMerchantReferenceResponse) result).order();
                } else if (result instanceof CancelOrderResponse) {
                    order = ((CancelOrderResponse) result).order();
                } else {
                    order = ((RecordFulfillmentResponse) result).order();
                    assertNotNull(order.paidAt(), "missing paid_at");
                }
                assertEquals(Long.MAX_VALUE, order.product().version(), name);
                assertEquals(9007199254740993L, order.offer().amountMinor(), name);
                assertEquals(Long.MAX_VALUE, order.offer().version(), name);
                assertEquals(9007199254740993L, order.revision(), name);
                assertEquals(123456789, order.createdAt().getNano(), name);
                assertEquals(Environment.TEST, order.environment());
                assertEquals(ProductKind.CONSUMABLE, order.product().kind());
                assertEquals("coins-100", order.product().sku());
                assertEquals("XTS", order.offer().currency());
            }
        }
    }

    @Test
    void businessResultsAreNotErrorsOrRetries() {
        Map<?, ?> business = (Map<?, ?>) FIXTURES.get("business");
        for (Map.Entry<?, ?> entry : business.entrySet()) {
            String name = (String) entry.getKey();
            for (Object item : (List<?>) entry.getValue()) {
                Map<?, ?> want = (Map<?, ?>) item;
                try (FakeServer s = new FakeServer()) {
                    s.token("pay");
                    String path = s(fixtureCase(name), "path");
                    s.on(path, r -> Response.json(200, Json.write(want)));
                    LinkClient c = TestSupport.builder(keys, s.url())
                        .retry(new RetryConfig(2, Duration.ofNanos(1), Duration.ofNanos(1))).build();
                    Object out = call(c, name, request(name));
                    assertEquals(1, s.requests(path).size(), "business result was retried");
                    String result;
                    Object order;
                    if (out instanceof CreateOrderResponse) {
                        result = ((CreateOrderResponse) out).result().value();
                        order = ((CreateOrderResponse) out).checkout();
                    } else if (out instanceof CancelOrderResponse) {
                        result = ((CancelOrderResponse) out).result().value();
                        order = ((CancelOrderResponse) out).order();
                    } else {
                        result = ((RecordFulfillmentResponse) out).result().value();
                        order = ((RecordFulfillmentResponse) out).order();
                    }
                    assertEquals(want.get("result"), result);
                    if (!want.containsKey("order")) {
                        assertNull(order, "absent order was fabricated");
                    } else {
                        assertNotNull(order);
                    }
                }
            }
        }
    }

    @Test
    void protoErrors() {
        for (Object item : (List<?>) FIXTURES.get("errors")) {
            Map<?, ?> tc = (Map<?, ?>) item;
            int status = ((Long) tc.get("status")).intValue();
            server.token("pay");
            server.on("/sdk/v1/miniapps/payments/orders/get", r -> Response.json(status, Json.write(tc.get("body")))
                .header("Retry-After", "2"));
            ApiException e = assertThrows(ApiException.class,
                () -> call(client(RetryConfig.none()), "GetOrder", request("GetOrder")));
            assertEquals(status, e.getStatusCode());
            assertEquals("req-payments", e.getRequestId());
            assertEquals("payment request rejected", e.getApiMessage());
            assertEquals("trace-payments", e.getDetails().get("trace_id"));
            assertEquals(status == 401 || status == 403, e instanceof AuthenticationException, "auth " + status);
            assertEquals(status == 429, e instanceof RateLimitException, "rate limit " + status);
            if (status == 429) {
                assertEquals("9007199254740993", ((Map<?, ?>) e.getDetails().get("rate_limit")).get("limit"));
                assertEquals("2", ((RateLimitException) e).getRetryAfter());
            }
            if (status == 422) {
                assertEquals(1, ((List<?>) e.getDetails().get("field_violations")).size());
            }
        }
    }

    @Test
    void scopesConcurrentCacheAndRetry() throws Exception {
        Map<?, ?> tc = fixtureCase("CreateOrder");
        Map<String, AtomicInteger> tokens = new ConcurrentHashMap<>();
        List<String> bodies = new ArrayList<>();
        AtomicInteger paymentCalls = new AtomicInteger();
        AtomicBoolean retryPhase = new AtomicBoolean();
        List<String> problems = new ArrayList<>();
        server.on("/oauth/v1/token", r -> {
            String scope = r.form().get("scope");
            int n = tokens.computeIfAbsent(scope, k -> new AtomicInteger()).incrementAndGet();
            return Response.json(200, "{\"access_token\":\"" + scope + "-" + n + "\",\"expires_in\":900}");
        });
        server.on("/sdk/v1/otp/send", r -> {
            if (!"Bearer otp-1".equals(r.header("Authorization"))) {
                problems.add("OTP token polluted: " + r.header("Authorization"));
            }
            return Response.json(200, "{\"status\":\"sent\"}");
        });
        server.on(s(tc, "path"), r -> {
            if (!r.header("Authorization").startsWith("Bearer payments-")) {
                problems.add("payment used OTP token");
            }
            if (retryPhase.get()) {
                synchronized (bodies) {
                    bodies.add(r.text());
                }
                switch (paymentCalls.incrementAndGet()) {
                    case 1:
                        return Response.json(503, "{\"code\":\"ERROR_CODE_UNAVAILABLE\"}");
                    case 2:
                        return Response.json(401, "{\"code\":\"ERROR_CODE_UNAUTHENTICATED\"}");
                    default:
                        break;
                }
            }
            return Response.json(200, Json.write(tc.get("response")));
        });
        LinkClient c = client(new RetryConfig(2, Duration.ofNanos(1), Duration.ofNanos(1)));
        SendOtpRequest otp = SendOtpRequest.builder().phone("85251234567").code("123456").build();
        List<Thread> threads = new ArrayList<>();
        List<Throwable> errors = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            final int n = i;
            Thread t = new Thread(() -> {
                try {
                    if (n % 2 == 0) {
                        c.otp().send(otp);
                    } else {
                        call(c, "CreateOrder", request("CreateOrder"));
                    }
                } catch (Throwable e) {
                    synchronized (errors) {
                        errors.add(e);
                    }
                }
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) {
            t.join();
        }
        assertTrue(errors.isEmpty(), errors.toString());
        retryPhase.set(true);
        call(c, "CreateOrder", request("CreateOrder"));
        c.otp().send(otp);
        assertTrue(problems.isEmpty(), problems.toString());
        assertEquals(1, tokens.get("otp").get());
        assertEquals(2, tokens.get("payments").get());
        assertEquals(2, tokens.size());
        assertEquals(3, bodies.size());
        assertEquals(bodies.get(0), bodies.get(1));
        assertEquals(bodies.get(1), bodies.get(2));
    }

    @Test
    void rejectsInvalidMutationBeforeIo() {
        LinkClient c = client(RetryConfig.none());
        Map<?, ?> q = request("CreateOrder");
        Map<?, ?> product = (Map<?, ?>) q.get("product");
        CreateOrderRequest valid = CreateOrderRequest.builder().appId(s(q, "app_id")).operationId(s(q, "operation_id"))
            .product(new ProductSnapshot(s(product, "sku"), 1, "x", ProductKind.CONSUMABLE))
            .payment(new PaymentTerms(1, "XTS", "m")).build();
        for (CreateOrderRequest bad : List.of(
            valid.toBuilder().operationId("").build(),
            valid.toBuilder().operationId("44444444-4444-4444-8444-44444444444A").build(),
            valid.toBuilder().operationId("00000000-0000-0000-0000-000000000000").build(),
            valid.toBuilder().payment(new PaymentTerms(-1, "XTS", "m")).build(),
            valid.toBuilder().payment(null).build(),
            valid.toBuilder().product(null).build(),
            valid.toBuilder().product(new ProductSnapshot("sku", 0, "x", ProductKind.CONSUMABLE)).build())) {
            ValidationException e = assertThrows(ValidationException.class, () -> c.payments().createOrder(bad));
            assertEquals("invalid payment request", e.getMessage());
        }
        assertThrows(ValidationException.class, () -> c.payments().cancelOrder(CancelOrderRequest.builder().build()));
        assertThrows(ValidationException.class, () -> c.payments().recordFulfillment(RecordFulfillmentRequest.builder()
            .operationId("44444444-4444-4444-8444-444444444444").build()));
        assertThrows(ValidationException.class, () -> c.payments().getOrder(null));
        assertTrue(server.requests().isEmpty());
    }

    @Test
    void contractViolationsAreInvalidResponses() {
        server.token("pay");
        String create = "/sdk/v1/miniapps/payments/orders";
        LinkClient c = client(RetryConfig.none());
        for (String body : new String[] {"{}", "{\"result\":\"CREATE_ORDER_RESULT_CODE_UNSPECIFIED\"}",
            "{\"result\":\"CREATE_ORDER_RESULT_CODE_OK\"}",
            "{\"result\":\"CREATE_ORDER_RESULT_CODE_OK\",\"checkout\":{\"order\":{}}}",
            "{\"result\":7}", "[]"}) {
            server.on(create, r -> Response.json(200, body));
            assertThrows(InvalidResponseException.class, () -> call(c, "CreateOrder", request("CreateOrder")), body);
        }
        server.on(create + "/get", r -> Response.json(200, "{}"));
        assertThrows(InvalidResponseException.class, () -> call(c, "GetOrder", request("GetOrder")));
        server.on(create + "/get", r -> Response.json(200, "{\"order\":{\"revision\":\"9223372036854775808\"}}"));
        assertThrows(InvalidResponseException.class, () -> call(c, "GetOrder", request("GetOrder")));
        server.on(create + "/get", r -> Response.json(200, "{\"order\":{\"created_at\":\"yesterday\"}}"));
        assertThrows(InvalidResponseException.class, () -> call(c, "GetOrder", request("GetOrder")));
        server.on(create + "/cancel", r -> Response.json(200, "{\"result\":\"CANCEL_ORDER_RESULT_CODE_OK\"}"));
        assertThrows(InvalidResponseException.class, () -> call(c, "CancelOrder", request("CancelOrder")));
        server.on(create + "/fulfillment", r -> Response.json(200,
            "{\"result\":\"RECORD_FULFILLMENT_RESULT_CODE_OK\"}"));
        assertThrows(InvalidResponseException.class, () -> call(c, "RecordFulfillment", request("RecordFulfillment")));
    }

    @Test
    void toleratesNumbersAndUnknownEnums() {
        server.token("pay");
        server.on("/sdk/v1/miniapps/payments/orders/get", r -> Response.json(200,
            "{\"order\":{\"order_id\":\"o\",\"revision\":9223372036854775807,\"status\":\"ORDER_STATUS_FUTURE\","
                + "\"created_at\":\"2026-10-28T05:00:00.5+05:00\"}}"));
        Order order = ((GetOrderResponse) call(client(RetryConfig.none()), "GetOrder", request("GetOrder"))).order();
        assertEquals(Long.MAX_VALUE, order.revision());
        assertEquals("ORDER_STATUS_FUTURE", order.status().value());
        assertFalse(order.status().isKnown());
        assertEquals(FulfillmentStatus.UNSPECIFIED, order.fulfillmentStatus());
        assertEquals(Environment.UNSPECIFIED, order.environment());
        assertEquals("2026-10-28T00:00:00.500Z", order.createdAt().toString());
        assertInstanceOf(Order.class, order);
    }
}
