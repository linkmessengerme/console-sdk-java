package me.linkmessenger.console.receipts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.FakeServer;
import me.linkmessenger.console.FakeServer.Response;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.LinkClient;
import me.linkmessenger.console.RetryConfig;
import me.linkmessenger.console.TestKeys;
import me.linkmessenger.console.TestSupport;
import me.linkmessenger.console.ValidationException;
import me.linkmessenger.console.internal.Idempotency;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ReceiptsTest {
    private static final String ID = "0b6c1d36-9a4e-4d3c-8f55-0a5b1f7a2c10";
    private static final String REF = "{\"id\":\"" + ID + "\",\"number\":\"A-1\",\"kind\":\"RECEIPT_KIND_SALE\","
        + "\"state\":\"paid\",\"revision\":1,\"delivery_status\":\"queued\","
        + "\"verify_url\":\"https://verify.example/r/abc\",\"issued_at\":\"2026-12-01T10:00:00Z\"}";

    private final FakeServer server = new FakeServer();
    private final TestKeys keys = TestKeys.generate();

    @AfterEach
    void close() {
        server.close();
    }

    private LinkClient client(String path, int status, String body) {
        server.on("/oauth/v1/token", r -> {
            assertEquals("receipts", r.form().get("scope"));
            return Response.json(200, "{\"access_token\":\"rcpt\",\"expires_in\":900}");
        });
        server.on(path, r -> Response.json(status, body));
        return TestSupport.builder(keys, server.url()).build();
    }

    private static CreateReceiptRequest sample() {
        return CreateReceiptRequest.builder().externalId("order-1").kind(ReceiptKind.SALE).phone("+15555550100")
            .currency("USD").locale("en-US").addLine(new Line("Green tea", null, 2, 450, 900)).deliveryFee(100).build();
    }

    private static String ok(String code) {
        return "{\"result\":\"" + code + "\",\"receipt\":" + REF + "}";
    }

    @Test
    void createSendsKeyAndScope() {
        LinkClient c = client("/sdk/v1/receipts", 200, ok(ReceiptResultCodes.CREATE_OK));
        ReceiptRef ref = c.receipts().create(sample());
        List<FakeServer.Request> calls = server.requests("/sdk/v1/receipts");
        assertEquals(1, calls.size());
        FakeServer.Request call = calls.get(0);
        assertEquals("POST", call.method());
        assertEquals("application/json", call.header("Content-Type"));
        assertEquals("Bearer rcpt", call.header("Authorization"));
        assertEquals(Idempotency.fromExternalId("order-1"), call.header("Idempotency-Key"));
        Map<?, ?> body = call.json();
        assertEquals("RECEIPT_KIND_SALE", body.get("kind"));
        assertEquals("+15555550100", body.get("phone"));
        assertEquals("USD", body.get("currency"));
        assertEquals("en-US", body.get("locale"));
        assertEquals("100", body.get("delivery_fee"));
        Map<?, ?> line = (Map<?, ?>) ((List<?>) body.get("lines")).get(0);
        assertEquals("450", line.get("unit_price"));
        assertEquals("900", line.get("amount"));
        assertEquals(2L, line.get("qty"));
        assertFalse(line.containsKey("pack"));
        for (String absent : List.of("discount", "total", "miniapp_subject", "due_at")) {
            assertFalse(body.containsKey(absent), absent + " must be omitted");
        }
        assertEquals(ID, ref.id());
        assertEquals(ReceiptKind.SALE, ref.kind());
        assertEquals("queued", ref.deliveryStatus());
        assertEquals(1, ref.revision());
        assertEquals(Instant.parse("2026-12-01T10:00:00Z"), ref.issuedAt());
    }

    @Test
    void createSendsOptionalFields() {
        LinkClient c = client("/sdk/v1/receipts", 200, ok(ReceiptResultCodes.CREATE_OK));
        c.receipts().create(CreateReceiptRequest.builder().kind(ReceiptKind.INVOICE)
            .miniappSubject(new MiniappSubject("app-1", "sub-1")).currency("USD").locale("en-US").discount(5).total(0L)
            .dueAt(Instant.parse("2026-12-31T00:00:00Z")).payment(new PaymentInfo(PaymentMethod.LINK_BALANCE, null))
            .build(), "k-1");
        Map<?, ?> body = server.requests("/sdk/v1/receipts").get(0).json();
        assertEquals(Map.of("app_id", "app-1", "sub", "sub-1"), body.get("miniapp_subject"));
        assertEquals("5", body.get("discount"));
        assertEquals("0", body.get("total"));
        assertEquals("2026-12-31T00:00:00Z", body.get("due_at"));
        assertEquals(Map.of("method", "PAYMENT_METHOD_LINK_BALANCE"), body.get("payment"));
        assertFalse(body.containsKey("phone"));
    }

    @Test
    void passesCallerKeyAndRejectsBadKeys() {
        LinkClient c = client("/sdk/v1/receipts", 200, ok(ReceiptResultCodes.CREATE_OK));
        c.receipts().create(sample(), "order-1:v1");
        assertEquals("order-1:v1", server.requests("/sdk/v1/receipts").get(0).header("Idempotency-Key"));
        assertThrows(ValidationException.class, () -> c.receipts().create(sample(), "bad key"));
        assertThrows(ValidationException.class, () -> c.receipts().create(sample(), "k".repeat(129)));
        assertThrows(ValidationException.class,
            () -> c.receipts().cancelInvoice(CancelInvoiceRequest.builder().externalId("x").build(), "bad key"));
        assertEquals(1, server.requests("/sdk/v1/receipts").size());
        c.receipts().create(sample(), "k".repeat(128));
        assertEquals(2, server.requests("/sdk/v1/receipts").size());
    }

    @Test
    void externalIdKeyMatchesSharedVector() {
        assertEquals("ext-3bf8b157c4238eefe5ae4a66eca81c6b887d4dce", Idempotency.fromExternalId("order-42"));
    }

    @Test
    void createWithoutKeyOrExternalIdFailsLocally() {
        LinkClient c = client("/sdk/v1/receipts", 200, ok(ReceiptResultCodes.CREATE_OK));
        ValidationException e = assertThrows(ValidationException.class,
            () -> c.receipts().create(sample().toBuilder().externalId(null).build()));
        assertTrue(e.getMessage().contains("externalId") && e.getMessage().contains("idempotency key"), e.getMessage());
        assertTrue(server.requests("/sdk/v1/receipts").isEmpty());
        c.receipts().create(sample().toBuilder().externalId(null).build(), "caller-key");
        assertEquals("caller-key", server.requests("/sdk/v1/receipts").get(0).header("Idempotency-Key"));
    }

    @Test
    void unknownKindInResponseIsKept() {
        String body = ok(ReceiptResultCodes.CREATE_OK).replace("RECEIPT_KIND_SALE", "RECEIPT_KIND_FUTURE");
        LinkClient c = client("/sdk/v1/receipts", 200, body);
        ReceiptRef ref = c.receipts().create(sample());
        assertEquals("RECEIPT_KIND_FUTURE", ref.kind().value());
        assertFalse(ref.kind().isKnown());
    }

    @Test
    void mapsRecipientNotFound() {
        LinkClient c = client("/sdk/v1/receipts", 404,
            "{\"result\":\"CREATE_RECEIPT_RESULT_CODE_RECIPIENT_NOT_FOUND\"}");
        RecipientNotFoundException e = assertThrows(RecipientNotFoundException.class,
            () -> c.receipts().create(sample()));
        assertEquals(ReceiptResultCodes.CREATE_RECIPIENT_NOT_FOUND, e.getResult());
        assertEquals("RECIPIENT_NOT_FOUND", e.getCode());
        assertEquals(404, e.getStatusCode());
        assertNull(e.getReceipt());
        assertInstanceOf(ApiException.class, e);
        assertSame(RecipientNotFoundException.class, e.getClass());
    }

    @Test
    void mapsEveryRefusal() {
        Object[][] cases = {
            {"IDEMPOTENCY_CONFLICT", 409, ReceiptIdempotencyConflictException.class},
            {"RECIPIENT_NOT_FOUND", 404, RecipientNotFoundException.class},
            {"RECIPIENT_LIMIT", 429, RecipientLimitException.class},
            {"MERCHANT_NOT_ENABLED", 403, MerchantNotEnabledException.class},
            {"PHONE_SEND_NOT_ALLOWED", 403, PhoneSendNotAllowedException.class},
            {"MINIAPP_NOT_IN_PROJECT", 403, MiniappNotInProjectException.class},
            {"INVALID_TOTALS", 422, InvalidTotalsException.class},
            {"REF_NOT_FOUND", 422, RefNotFoundException.class},
            {"REFUND_EXCEEDS_TOTAL", 422, RefundExceedsTotalException.class},
            {"SENDER_NOT_READY", 503, SenderNotReadyException.class},
        };
        for (Object[] tc : cases) {
            try (FakeServer s = new FakeServer()) {
                s.token("rcpt");
                s.on("/sdk/v1/receipts", r -> Response.json((Integer) tc[1],
                    "{\"result\":\"CREATE_RECEIPT_RESULT_CODE_" + tc[0] + "\"}"));
                LinkClient c = TestSupport.builder(keys, s.url()).build();
                ReceiptResultException e = assertThrows(ReceiptResultException.class,
                    () -> c.receipts().create(sample()));
                assertSame(tc[2], e.getClass(), (String) tc[0]);
                assertEquals(tc[0], e.getCode());
                assertTrue(e.getMessage().endsWith("(CREATE_RECEIPT_RESULT_CODE_" + tc[0] + ")"), e.getMessage());
            }
        }
    }

    @Test
    void markPaidInvoiceClosedKeepsReceipt() {
        String path = "/sdk/v1/receipts/invoices/mark-paid";
        LinkClient c = client(path, 409, ok(ReceiptResultCodes.MARK_PAID_INVOICE_CLOSED));
        InvoiceClosedException e = assertThrows(InvoiceClosedException.class,
            () -> c.receipts().markInvoicePaid(MarkInvoicePaidRequest.builder().externalId("inv-1")
                .payment(new PaymentInfo(PaymentMethod.CARD_ONLINE, "Visa 6411")).build()));
        assertNotNull(e.getReceipt());
        assertEquals(ID, e.getReceipt().id());
        FakeServer.Request call = server.requests(path).get(0);
        assertEquals("paid-" + Idempotency.fromExternalId("inv-1"), call.header("Idempotency-Key"));
        assertEquals("inv-1", call.json().get("external_id"));
        assertEquals(Map.of("method", "PAYMENT_METHOD_CARD_ONLINE", "label", "Visa 6411"), call.json().get("payment"));
    }

    @Test
    void markPaidByReceiptIdUsesPaidKey() {
        String path = "/sdk/v1/receipts/invoices/mark-paid";
        LinkClient c = client(path, 200, ok(ReceiptResultCodes.MARK_PAID_OK));
        c.receipts().markInvoicePaid(MarkInvoicePaidRequest.builder().receiptId(ID).build());
        assertEquals("paid-" + ID, server.requests(path).get(0).header("Idempotency-Key"));
    }

    @Test
    void cancelMapsNotInvoiceAndNotFound() {
        String path = "/sdk/v1/receipts/invoices/cancel";
        LinkClient c = client(path, 422, "{\"result\":\"CANCEL_INVOICE_RESULT_CODE_NOT_INVOICE\"}");
        assertThrows(NotInvoiceException.class, () -> c.receipts().cancelInvoice(
            CancelInvoiceRequest.builder().receiptId(ID).reason("duplicate").build()));
        FakeServer.Request call = server.requests(path).get(0);
        assertEquals("cancel-" + ID, call.header("Idempotency-Key"));
        assertEquals("duplicate", call.json().get("reason"));
        assertEquals(ID, call.json().get("receipt_id"));
        server.on(path, r -> Response.json(404, "{\"result\":\"CANCEL_INVOICE_RESULT_CODE_NOT_FOUND\"}"));
        assertThrows(ReceiptNotFoundException.class,
            () -> c.receipts().cancelInvoice(CancelInvoiceRequest.builder().externalId("x").build()));
    }

    @Test
    void validatesBeforeIo() {
        LinkClient c = client("/sdk/v1/receipts", 200, "{}");
        for (MarkInvoicePaidRequest req : List.of(MarkInvoicePaidRequest.builder().build(),
            MarkInvoicePaidRequest.builder().receiptId("a").externalId("b").build())) {
            assertThrows(ValidationException.class, () -> c.receipts().markInvoicePaid(req));
        }
        assertThrows(ValidationException.class, () -> c.receipts().cancelInvoice(CancelInvoiceRequest.builder()
            .build()));
        assertThrows(ValidationException.class, () -> c.receipts().create(sample().toBuilder().kind(null).build()));
        assertThrows(ValidationException.class,
            () -> c.receipts().create(sample().toBuilder().kind(ReceiptKind.UNSPECIFIED).build()));
        assertThrows(ValidationException.class, () -> c.receipts().create(sample().toBuilder()
            .miniappSubject(new MiniappSubject("app", "sub")).build()));
        assertThrows(ValidationException.class, () -> c.receipts().get(" "));
        assertThrows(ValidationException.class, () -> c.receipts().getByExternalId(null));
        assertTrue(server.requests().isEmpty());
    }

    @Test
    void getParsesLinesMoneyAndDeliveryError() {
        LinkClient c = client("/sdk/v1/receipts/get", 200, "{\"receipt\":{\"id\":\"" + ID + "\","
            + "\"external_id\":\"order-1\",\"number\":\"A-1\",\"kind\":\"RECEIPT_KIND_INVOICE\",\"state\":\"awaiting\","
            + "\"revision\":3,\"delivery_status\":\"failed\",\"delivery_error\":\"PRICE_NOT_SET\",\"verify_url\":\"\","
            + "\"issued_at\":\"2026-12-01T10:00:00Z\",\"currency\":\"USD\",\"total\":\"9007199254740993\","
            + "\"refunded_total\":\"250\",\"due_at\":\"2026-12-31T00:00:00Z\",\"lines\":[{\"name\":\"Tea\","
            + "\"pack\":\"100 g\",\"qty\":2.5,\"unit_price\":\"500\",\"amount\":\"1250\"}]}}");
        Receipt got = c.receipts().get(ID);
        FakeServer.Request call = server.requests("/sdk/v1/receipts/get").get(0);
        assertNull(call.header("Idempotency-Key"));
        assertEquals(Map.of("receipt_id", ID), call.json());
        assertEquals(9007199254740993L, got.total());
        assertEquals(250, got.refundedTotal());
        assertEquals("failed", got.deliveryStatus());
        assertEquals("PRICE_NOT_SET", got.deliveryError());
        assertEquals(ReceiptKind.INVOICE, got.kind());
        assertEquals(3, got.revision());
        assertNotNull(got.dueAt());
        assertNull(got.paidAt());
        assertEquals("USD", got.currency());
        assertEquals(List.of(new Line("Tea", "100 g", 2.5, 500, 1250)), got.lines());
    }

    @Test
    void getByExternalIdUsesPathAndNoKey() {
        String path = "/sdk/v1/receipts/by-external-id";
        LinkClient c = client(path, 200, "{\"receipt\":{\"id\":\"" + ID + "\",\"external_id\":\"order-1\","
            + "\"kind\":\"RECEIPT_KIND_SALE\",\"total\":\"10\"}}");
        Receipt got = c.receipts().getByExternalId("order-1");
        assertEquals("order-1", got.externalId());
        assertEquals(10, got.total());
        assertTrue(got.lines().isEmpty());
        FakeServer.Request call = server.requests(path).get(0);
        assertNull(call.header("Idempotency-Key"));
        assertEquals(Map.of("external_id", "order-1"), call.json());
    }

    @Test
    void unknownAndMissingResults() {
        LinkClient c = client("/sdk/v1/receipts", 409, "{\"result\":\"CREATE_RECEIPT_RESULT_CODE_FUTURE\"}");
        ReceiptResultException e = assertThrows(ReceiptResultException.class, () -> c.receipts().create(sample()));
        assertSame(ReceiptResultException.class, e.getClass());
        assertEquals("FUTURE", e.getCode());
        server.on("/sdk/v1/receipts", r -> Response.json(400, "{\"code\":\"ERROR_CODE_INVALID_ARGUMENT\"}"));
        ApiException plain = assertThrows(ApiException.class, () -> c.receipts().create(sample()));
        assertSame(ApiException.class, plain.getClass());
        server.on("/sdk/v1/receipts", r -> Response.json(200, ok(ReceiptResultCodes.MARK_PAID_OK)));
        assertThrows(InvalidResponseException.class, () -> c.receipts().create(sample()));
        server.on("/sdk/v1/receipts", r -> Response.json(200, "{\"result\":\"CREATE_RECEIPT_RESULT_CODE_OK\"}"));
        assertThrows(InvalidResponseException.class, () -> c.receipts().create(sample()));
    }

    @Test
    void refusalsAreNeverRetriedEvenWith429Or503() {
        Object[][] cases = {
            {429, "RECIPIENT_LIMIT", RecipientLimitException.class},
            {503, "SENDER_NOT_READY", SenderNotReadyException.class},
        };
        for (Object[] tc : cases) {
            try (FakeServer s = new FakeServer()) {
                s.token("rcpt");
                s.on("/sdk/v1/receipts", r -> Response.json((Integer) tc[0],
                    "{\"result\":\"CREATE_RECEIPT_RESULT_CODE_" + tc[1] + "\"}"));
                LinkClient c = TestSupport.builder(keys, s.url())
                    .retry(new RetryConfig(2, Duration.ofNanos(1), Duration.ofNanos(1))).build();
                ReceiptResultException e = assertThrows(ReceiptResultException.class,
                    () -> c.receipts().create(sample()));
                assertSame(tc[2], e.getClass(), (String) tc[1]);
                assertEquals(1, s.requests("/sdk/v1/receipts").size(), (String) tc[1]);
            }
        }
    }

    @Test
    void gatewayErrorWithoutResultIsRetriedWithSameKey() {
        server.token("rcpt");
        server.on("/sdk/v1/receipts", r -> Response.json(503, "{\"code\":\"ERROR_CODE_UNAVAILABLE\","
            + "\"detail\":\"receipts dependency unavailable; retry the same request\"}"));
        LinkClient c = TestSupport.builder(keys, server.url())
            .retry(new RetryConfig(2, Duration.ofNanos(1), Duration.ofNanos(1))).build();
        ApiException e = assertThrows(ApiException.class, () -> c.receipts().create(sample()));
        assertSame(ApiException.class, e.getClass());
        assertEquals("ERROR_CODE_UNAVAILABLE", e.getCode());
        List<FakeServer.Request> calls = server.requests("/sdk/v1/receipts");
        assertEquals(3, calls.size());
        for (FakeServer.Request call : calls) {
            assertEquals(Idempotency.fromExternalId("order-1"), call.header("Idempotency-Key"));
            assertEquals(calls.get(0).text(), call.text());
        }
    }

    @Test
    void createRequiresCurrencyAndLocaleBeforeIo() {
        LinkClient c = client("/sdk/v1/receipts", 200, ok(ReceiptResultCodes.CREATE_OK));
        List<CreateReceiptRequest> invalid = List.of(
            sample().toBuilder().currency(null).build(),
            sample().toBuilder().currency("").build(),
            sample().toBuilder().currency("usd").build(),
            sample().toBuilder().currency("USDT").build(),
            sample().toBuilder().locale(null).build(),
            sample().toBuilder().locale("").build(),
            sample().toBuilder().locale("en_US").build(),
            sample().toBuilder().locale("en" + "-abcdefgh".repeat(4)).build());
        for (CreateReceiptRequest req : invalid) {
            ValidationException e = assertThrows(ValidationException.class, () -> c.receipts().create(req));
            assertTrue(e.getMessage().contains("currency is required: an ISO 4217 code in upper case, such as USD")
                || e.getMessage().contains("locale is required: a BCP 47 language tag, such as en-US"), e.getMessage());
        }
        assertTrue(server.requests().isEmpty());
        c.receipts().create(sample().toBuilder().locale("zh-Hant-TW").build());
        assertEquals("zh-Hant-TW", server.requests("/sdk/v1/receipts").get(0).json().get("locale"));
    }
}
