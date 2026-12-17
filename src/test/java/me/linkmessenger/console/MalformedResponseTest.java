package me.linkmessenger.console;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import me.linkmessenger.console.FakeServer.Response;
import me.linkmessenger.console.otp.SendOtpRequest;
import me.linkmessenger.console.payments.CancelOrderRequest;
import me.linkmessenger.console.payments.CreateOrderRequest;
import me.linkmessenger.console.payments.GetOrderByMerchantReferenceRequest;
import me.linkmessenger.console.payments.GetOrderRequest;
import me.linkmessenger.console.payments.PaymentTerms;
import me.linkmessenger.console.payments.ProductKind;
import me.linkmessenger.console.payments.ProductSnapshot;
import me.linkmessenger.console.payments.RecordFulfillmentRequest;
import me.linkmessenger.console.receipts.CancelInvoiceRequest;
import me.linkmessenger.console.receipts.CreateReceiptRequest;
import me.linkmessenger.console.receipts.Line;
import me.linkmessenger.console.receipts.MarkInvoicePaidRequest;
import me.linkmessenger.console.receipts.ReceiptKind;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Malformed server input must surface only as {@link LinkException}, never as another runtime exception. */
class MalformedResponseTest {
    private static final String APP = "33333333-3333-4333-8333-333333333333";
    private static final String ORDER = "66666666-6666-4666-8666-666666666666";
    private static final String OP = "44444444-4444-4444-8444-444444444444";
    private static final String MINI_TOKEN = "ma_" + "x".repeat(43);

    /** Field names read anywhere in product, error and UserInfo answers. */
    private static final String[] FIELDS = {"result", "receipt", "order", "checkout", "checkout_session_id",
        "method_available", "id", "external_id", "number", "kind", "state", "revision", "delivery_status",
        "delivery_error", "verify_url", "issued_at", "currency", "lines", "name", "pack", "qty", "unit_price",
        "amount", "total", "refunded_total", "due_at", "paid_at", "created_at", "expires_at", "product", "offer",
        "offer_id", "sku", "version", "amount_minor", "method", "environment", "status", "fulfillment_status",
        "order_id", "app_id", "merchant_order_id", "buyer_sub", "request_id", "phone", "template_used",
        "locale_used", "sub", "preferred_username", "picture", "phone_number", "phone_number_verified", "profile",
        "username", "avatar_url", "error", "code", "message", "details", "detail", "trace_id", "field_violations",
        "rate_limit", "access_token", "expires_in", "token_type", "error_description"};

    /** JSON values of every shape, including out-of-range numbers and malformed timestamps. */
    private static final String[] VALUES = {"null", "0", "-1", "9223372036854775807", "-9223372036854775808",
        "92233720368547758070", "-92233720368547758070", "1.5", "1e400", "-1e400", "1e-400", "true", "\"\"",
        "\"x\"", "\"9223372036854775808\"", "\"-0\"", "\"2026-13-45T99:99:99Z\"", "\"+999999999-12-31T23:59:59Z\"",
        "\"t\\r\\nX: 1\"", "\"\\u0000\"", "[]", "[null]", "[1,\"a\",{}]", "{}", "{\"a\":[]}"};

    private final FakeServer server = new FakeServer();
    private final TestKeys keys = TestKeys.generate();

    @AfterEach
    void close() {
        server.close();
    }

    private static String objectOf(String value) {
        StringBuilder sb = new StringBuilder("{");
        for (String f : FIELDS) {
            if (sb.length() > 1) {
                sb.append(',');
            }
            sb.append('"').append(f).append("\":").append(value);
        }
        return sb.append('}').toString();
    }

    private static List<byte[]> bodies() {
        List<String> texts = new ArrayList<>(List.of("", "null", "[]", "\"x\"", "1", "true", "{", "{\"a\":",
            "{\"a\":1}x", "[".repeat(5000) + "]".repeat(5000), "{\"a\":" + "[".repeat(100) + "]".repeat(100) + "}"));
        for (String v : VALUES) {
            String all = objectOf(v);
            texts.add(all);
            texts.add("{\"result\":\"CREATE_RECEIPT_RESULT_CODE_OK\",\"receipt\":" + all + ",\"order\":" + all
                + ",\"checkout\":{\"order\":" + all + "},\"error\":" + all + ",\"lines\":[" + all + "]}");
            texts.add("{\"receipt\":{\"id\":\"r\",\"lines\":[" + all + "]},\"order\":{\"product\":" + all
                + ",\"offer\":" + all + "},\"profile\":" + all + "}");
        }
        List<byte[]> out = new ArrayList<>();
        for (String t : texts) {
            out.add(t.getBytes(StandardCharsets.UTF_8));
        }
        out.add(new byte[] {'{', '"', 'a', '"', ':', '"', (byte) 0xC3, (byte) 0x28, '"', '}'});
        out.add(new byte[] {(byte) 0xFF, (byte) 0xFE, 0});
        return out;
    }

    private static Map<String, Consumer<LinkClient>> calls() {
        Map<String, Consumer<LinkClient>> m = new LinkedHashMap<>();
        m.put("otp.send", c -> c.otp().send(SendOtpRequest.builder().phone("+85251234567").code("1234").build()));
        m.put("payments.createOrder", c -> c.payments().createOrder(CreateOrderRequest.builder().appId(APP)
            .operationId(OP).merchantOrderId("m-1").buyerSub("buyer")
            .product(new ProductSnapshot("sku", 1, "Coins", ProductKind.CONSUMABLE))
            .payment(new PaymentTerms(100, "XTS", "test_method")).build()));
        m.put("payments.getOrder", c -> c.payments().getOrder(GetOrderRequest.builder().appId(APP).orderId(ORDER)
            .build()));
        m.put("payments.getOrderByMerchantReference", c -> c.payments().getOrderByMerchantReference(
            GetOrderByMerchantReferenceRequest.builder().appId(APP).merchantOrderId("m-1").build()));
        m.put("payments.cancelOrder", c -> c.payments().cancelOrder(CancelOrderRequest.builder().appId(APP)
            .orderId(ORDER).operationId(OP).build()));
        m.put("payments.recordFulfillment", c -> c.payments().recordFulfillment(RecordFulfillmentRequest.builder()
            .appId(APP).orderId(ORDER).operationId(OP).receiptId("rcpt-1").sku("sku").productVersion(1)
            .buyerSub("buyer").build()));
        m.put("receipts.create", c -> c.receipts().create(CreateReceiptRequest.builder().externalId("order-1")
            .kind(ReceiptKind.SALE).phone("+15555550100").currency("USD").locale("en-US")
            .addLine(new Line("Green tea", null, 2, 450, 900)).build()));
        m.put("receipts.get", c -> c.receipts().get("r-1"));
        m.put("receipts.getByExternalId", c -> c.receipts().getByExternalId("order-1"));
        m.put("receipts.markInvoicePaid", c -> c.receipts().markInvoicePaid(MarkInvoicePaidRequest.builder()
            .externalId("inv-1").build()));
        m.put("receipts.cancelInvoice", c -> c.receipts().cancelInvoice(CancelInvoiceRequest.builder()
            .externalId("inv-1").build()));
        m.put("login.getUserInfo", c -> c.login().getUserInfo("user-token"));
        m.put("miniApps.getUserInfo", c -> c.miniApps().getUserInfo(MINI_TOKEN));
        return m;
    }

    private static void expectOnlyLinkExceptions(String what, Runnable call) {
        try {
            call.run();
        } catch (LinkException e) {
            return;
        } catch (RuntimeException | StackOverflowError e) {
            fail(what + ": " + e.getClass().getName() + " escaped instead of a LinkException", e);
        }
    }

    @Test
    void productAnswersOfAnyShapeRaiseOnlyLinkExceptions() {
        server.token("tok");
        LinkClient client = TestSupport.builder(keys, server.url()).build();
        List<byte[]> bodies = bodies();
        Map<String, Consumer<LinkClient>> calls = calls();
        // Every method decodes its own 2xx answer. Error answers go through the shared decoder, the receipts
        // refusal decoder or the fixed UserInfo mapping, so one method of each kind covers them; 401 also re-mints.
        List<String> errorCalls = List.of("otp.send", "payments.createOrder", "receipts.create",
            "login.getUserInfo");
        int checked = 0;
        for (int status : new int[] {200, 400, 401}) {
            for (byte[] body : bodies) {
                Response response = Response.of(status, "application/json", body).header("Retry-After", "soon");
                for (String path : new String[] {"/sdk/v1/otp/send", "/sdk/v1/miniapps/payments/orders",
                    "/sdk/v1/miniapps/payments/orders/get", "/sdk/v1/miniapps/payments/orders/by-merchant-reference",
                    "/sdk/v1/miniapps/payments/orders/cancel", "/sdk/v1/miniapps/payments/orders/fulfillment",
                    "/sdk/v1/receipts", "/sdk/v1/receipts/get", "/sdk/v1/receipts/by-external-id",
                    "/sdk/v1/receipts/invoices/mark-paid", "/sdk/v1/receipts/invoices/cancel",
                    "/oauth/v1/userinfo", "/miniapps/v1/userinfo"}) {
                    server.on(path, r -> response);
                }
                for (Map.Entry<String, Consumer<LinkClient>> call : calls.entrySet()) {
                    if (status != 200 && !errorCalls.contains(call.getKey())) {
                        continue;
                    }
                    String what = call.getKey() + " status " + status + " body "
                        + new String(body, StandardCharsets.UTF_8);
                    expectOnlyLinkExceptions(what, () -> call.getValue().accept(client));
                    checked++;
                }
            }
        }
        assertEquals(bodies.size() * (calls.size() + 2 * errorCalls.size()), checked);
    }

    @Test
    void tokenAnswersOfAnyShapeRaiseOnlyLinkExceptions() {
        server.on("/sdk/v1/otp/send", r -> Response.json(200, "{}"));
        List<byte[]> bodies = bodies();
        for (String v : VALUES) {
            bodies.add(("{\"access_token\":\"tok\",\"expires_in\":" + v + "}").getBytes(StandardCharsets.UTF_8));
            bodies.add(("{\"access_token\":" + v + ",\"expires_in\":900}").getBytes(StandardCharsets.UTF_8));
            bodies.add(("{\"error\":" + v + ",\"error_description\":" + v + "}").getBytes(StandardCharsets.UTF_8));
        }
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        for (int status : new int[] {200, 400, 503}) {
            for (byte[] body : bodies) {
                server.on("/oauth/v1/token", r -> Response.of(status, "application/json", body));
                // A fresh client per answer, so no token stays cached from a previous one.
                LinkClient client = TestSupport.builder(keys, server.url()).httpClient(http).build();
                expectOnlyLinkExceptions("token status " + status + " body " + new String(body, StandardCharsets.UTF_8),
                    () -> client.otp().send(SendOtpRequest.builder().phone("+85251234567").code("1234").build()));
            }
        }
    }
}
