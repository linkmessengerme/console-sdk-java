package me.linkmessenger.console.receipts;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.LinkException;
import me.linkmessenger.console.ValidationException;
import me.linkmessenger.console.internal.Idempotency;
import me.linkmessenger.console.internal.Json;
import me.linkmessenger.console.internal.JsonException;
import me.linkmessenger.console.internal.RequestOptions;
import me.linkmessenger.console.internal.Transport;
import me.linkmessenger.console.internal.Wire;

/**
 * Online receipts ({@code /sdk/v1/receipts}, scope {@code receipts}). Obtain it from {@code LinkClient.receipts()}.
 *
 * <p>Write calls always send an {@code Idempotency-Key} (1-128 letters, digits, {@code _}, {@code -} or
 * {@code :}); the SDK never invents a random one, so a retry cannot create a duplicate receipt. {@code create}
 * needs your key or an {@code externalId}; with only the external id the key is {@code ext-} plus the first 40
 * hex characters of the SHA-256 of the external id. Mark-paid and cancel default to {@code paid-<receiptId>} and
 * {@code cancel-<receiptId>}. The service stores the key of {@code create} for 24 hours; mark-paid and cancel are
 * idempotent by state. Domain refusals are thrown as {@link ReceiptResultException} subclasses; a refusal is final and
 * is never retried, even with HTTP 429 or 503.
 */
public final class ReceiptsService {
    private static final String BASE = "/sdk/v1/receipts";
    private static final int MAX_KEY_LENGTH = 128;
    private static final int MAX_LOCALE_LENGTH = 35;
    private static final Pattern CURRENCY = Pattern.compile("^[A-Z]{3}$");
    private static final Pattern LOCALE = Pattern.compile("^[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*$");
    private static final String[] PREFIXES = {
        "CREATE_RECEIPT_RESULT_CODE_", "MARK_INVOICE_PAID_RESULT_CODE_", "CANCEL_INVOICE_RESULT_CODE_",
    };
    private static final Map<String, String> MESSAGES = Map.ofEntries(
        Map.entry("IDEMPOTENCY_CONFLICT", "receipt idempotency conflict"),
        Map.entry("RECIPIENT_NOT_FOUND", "receipt recipient not found"),
        Map.entry("RECIPIENT_LIMIT", "receipt recipient limit reached"),
        Map.entry("MERCHANT_NOT_ENABLED", "merchant is not enabled for receipts"),
        Map.entry("PHONE_SEND_NOT_ALLOWED", "sending receipts by phone is not allowed"),
        Map.entry("MINIAPP_NOT_IN_PROJECT", "mini app is not in the project"),
        Map.entry("INVALID_TOTALS", "receipt totals do not add up"),
        Map.entry("REF_NOT_FOUND", "referenced receipt not found"),
        Map.entry("REFUND_EXCEEDS_TOTAL", "refund exceeds the receipt total"),
        Map.entry("SENDER_NOT_READY", "receipt sender is not ready, retry later with the same key"),
        Map.entry("NOT_FOUND", "receipt not found"),
        Map.entry("NOT_INVOICE", "receipt is not an invoice"),
        Map.entry("INVOICE_CLOSED", "invoice is closed"));
    private static final Wire WIRE = new Wire("invalid receipts response");

    private final Transport transport;

    /**
     * Internal: use {@code LinkClient.receipts()}.
     *
     * @param transport the {@code receipts} scope transport
     */
    public ReceiptsService(Transport transport) {
        this.transport = transport;
    }

    /**
     * Issues a receipt; the idempotency key is derived from {@code externalId}.
     *
     * @param request the request
     * @return the created receipt, or the one already stored for the same key and request
     * @throws ValidationException when the request is invalid (for example without a currency or locale) or has
     *     neither an external id nor a key (before any I/O)
     * @throws ReceiptResultException for a domain refusal
     * @throws ApiException for other non-2xx answers
     */
    public ReceiptRef create(CreateReceiptRequest request) {
        return create(request, null);
    }

    /**
     * Issues a receipt.
     *
     * @param request the request
     * @param idempotencyKey the key; {@code null} or blank derives one from {@code externalId}
     * @return the created receipt, or the one already stored for the same key and request
     * @throws ValidationException when the request or key is invalid (before any I/O)
     * @throws ReceiptResultException for a domain refusal
     * @throws ApiException for other non-2xx answers
     */
    public ReceiptRef create(CreateReceiptRequest request, String idempotencyKey) {
        if (request == null) {
            throw new ValidationException("invalid receipts request: request is required");
        }
        if (request.getKind() == null || request.getKind().equals(ReceiptKind.UNSPECIFIED)) {
            throw new ValidationException("invalid receipts request: kind is required");
        }
        if (!isEmpty(request.getPhone()) && request.getMiniappSubject() != null) {
            throw new ValidationException("invalid receipts request: set either phone or miniappSubject, not both");
        }
        String currency = request.getCurrency();
        if (currency == null || !CURRENCY.matcher(currency).matches()) {
            throw new ValidationException(
                "invalid receipts request: currency is required: an ISO 4217 code in upper case, such as USD");
        }
        String locale = request.getLocale();
        if (locale == null || locale.length() > MAX_LOCALE_LENGTH || !LOCALE.matcher(locale).matches()) {
            throw new ValidationException(
                "invalid receipts request: locale is required: a BCP 47 language tag, such as en-US");
        }
        String key = blank(idempotencyKey) ? null : idempotencyKey;
        if (key == null) {
            if (isEmpty(request.getExternalId())) {
                throw new ValidationException("invalid receipts request: set externalId or pass an idempotency key"
                    + " (create never generates a random key, a retry could duplicate the receipt)");
            }
            key = Idempotency.fromExternalId(request.getExternalId());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        putIfSet(body, "external_id", request.getExternalId());
        body.put("kind", request.getKind().value());
        putIfSet(body, "phone", request.getPhone());
        if (request.getMiniappSubject() != null) {
            Map<String, Object> subject = new LinkedHashMap<>();
            subject.put("app_id", str(request.getMiniappSubject().appId()));
            subject.put("sub", str(request.getMiniappSubject().sub()));
            body.put("miniapp_subject", subject);
        }
        putIfSet(body, "number", request.getNumber());
        body.put("currency", currency);
        body.put("locale", locale);
        if (!request.getLines().isEmpty()) {
            List<Object> lines = new ArrayList<>();
            for (Line line : request.getLines()) {
                Map<String, Object> l = new LinkedHashMap<>();
                l.put("name", str(line.name()));
                putIfSet(l, "pack", line.pack());
                l.put("qty", line.qty());
                l.put("unit_price", Long.toString(line.unitPrice()));
                l.put("amount", Long.toString(line.amount()));
                lines.add(l);
            }
            body.put("lines", lines);
        }
        if (request.getDeliveryFee() != 0) {
            body.put("delivery_fee", Long.toString(request.getDeliveryFee()));
        }
        if (request.getDiscount() != 0) {
            body.put("discount", Long.toString(request.getDiscount()));
        }
        if (request.getPayment() != null) {
            body.put("payment", payment(request.getPayment()));
        }
        putIfSet(body, "purpose", request.getPurpose());
        putIfSet(body, "ref_receipt_id", request.getRefReceiptId());
        if (request.getDueAt() != null) {
            body.put("due_at", Wire.formatTime(request.getDueAt()));
        }
        if (request.getTotal() != null) {
            body.put("total", request.getTotal().toString());
        }
        return write(BASE, body, ReceiptResultCodes.CREATE_OK, key);
    }

    /**
     * Marks an invoice paid with the default key {@code paid-<receiptId>}. Marking a paid invoice again answers OK.
     *
     * @param request the request with exactly one of receipt id or external id
     * @return the receipt
     * @throws ValidationException when the request is invalid (before any I/O)
     * @throws ReceiptResultException for a domain refusal, such as {@link InvoiceClosedException}
     * @throws ApiException for other non-2xx answers
     */
    public ReceiptRef markInvoicePaid(MarkInvoicePaidRequest request) {
        return markInvoicePaid(request, null);
    }

    /**
     * Marks an invoice paid. Marking a paid invoice again answers OK.
     *
     * @param request the request with exactly one of receipt id or external id
     * @param idempotencyKey the key; {@code null} or blank uses the default derived from the receipt id
     * @return the receipt
     * @throws ValidationException when the request or key is invalid (before any I/O)
     * @throws ReceiptResultException for a domain refusal, such as {@link InvoiceClosedException}
     * @throws ApiException for other non-2xx answers
     */
    public ReceiptRef markInvoicePaid(MarkInvoicePaidRequest request, String idempotencyKey) {
        if (request == null) {
            throw new ValidationException("invalid receipts request: request is required");
        }
        Map<String, Object> body = invoiceRef(request.getReceiptId(), request.getExternalId());
        if (request.getPayment() != null) {
            body.put("payment", payment(request.getPayment()));
        }
        if (request.getPaidAt() != null) {
            body.put("paid_at", Wire.formatTime(request.getPaidAt()));
        }
        return write(BASE + "/invoices/mark-paid", body, ReceiptResultCodes.MARK_PAID_OK,
            blank(idempotencyKey) ? stateKey("paid-", request.getReceiptId(), request.getExternalId())
                : idempotencyKey);
    }

    /**
     * Cancels an invoice with the default key {@code cancel-<receiptId>}.
     *
     * @param request the request with exactly one of receipt id or external id
     * @return the receipt
     * @throws ValidationException when the request is invalid (before any I/O)
     * @throws ReceiptResultException for a domain refusal, such as {@link NotInvoiceException}
     * @throws ApiException for other non-2xx answers
     */
    public ReceiptRef cancelInvoice(CancelInvoiceRequest request) {
        return cancelInvoice(request, null);
    }

    /**
     * Cancels an invoice. Idempotent by state.
     *
     * @param request the request with exactly one of receipt id or external id
     * @param idempotencyKey the key; {@code null} or blank uses the default derived from the receipt id
     * @return the receipt
     * @throws ValidationException when the request or key is invalid (before any I/O)
     * @throws ReceiptResultException for a domain refusal, such as {@link NotInvoiceException}
     * @throws ApiException for other non-2xx answers
     */
    public ReceiptRef cancelInvoice(CancelInvoiceRequest request, String idempotencyKey) {
        if (request == null) {
            throw new ValidationException("invalid receipts request: request is required");
        }
        Map<String, Object> body = invoiceRef(request.getReceiptId(), request.getExternalId());
        putIfSet(body, "reason", request.getReason());
        return write(BASE + "/invoices/cancel", body, ReceiptResultCodes.CANCEL_OK,
            blank(idempotencyKey) ? stateKey("cancel-", request.getReceiptId(), request.getExternalId())
                : idempotencyKey);
    }

    /**
     * Reads a receipt by its Link id. Retried on transient failures; no idempotency key is sent.
     *
     * @param receiptId the receipt id
     * @return the receipt
     * @throws ValidationException when the id is blank
     * @throws ApiException for non-2xx answers; an unknown id (or another merchant's) is HTTP 404
     */
    public Receipt get(String receiptId) {
        if (receiptId == null || receiptId.isBlank()) {
            throw new ValidationException("invalid receipts request: receiptId is required");
        }
        return read(BASE + "/get", Map.of("receipt_id", receiptId));
    }

    /**
     * Reads a receipt by your external id. Retried on transient failures; no idempotency key is sent.
     *
     * @param externalId your id of the receipt
     * @return the receipt
     * @throws ValidationException when the id is blank
     * @throws ApiException for non-2xx answers; an unknown id is HTTP 404
     */
    public Receipt getByExternalId(String externalId) {
        if (externalId == null || externalId.isBlank()) {
            throw new ValidationException("invalid receipts request: externalId is required");
        }
        return read(BASE + "/by-external-id", Map.of("external_id", externalId));
    }

    private Receipt read(String path, Map<String, Object> body) {
        Object tree = transport.postJson(path, body, RequestOptions.retrySafeCall());
        Map<?, ?> m = tree == null ? Map.of() : WIRE.object(tree);
        Map<?, ?> r = WIRE.optObject(m, "receipt");
        if (r == null) {
            throw WIRE.invalid("receipt");
        }
        Receipt receipt = receipt(r);
        if (receipt.id().isEmpty()) {
            throw WIRE.invalid("receipt.id");
        }
        return receipt;
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** Default key of mark-paid or cancel: prefix plus the receipt id, or the external id key if only that is set. */
    private static String stateKey(String prefix, String receiptId, String externalId) {
        return prefix + (isEmpty(receiptId) ? Idempotency.fromExternalId(externalId) : receiptId);
    }

    private ReceiptRef write(String path, Map<String, Object> body, String okResult, String idempotencyKey) {
        String key = Idempotency.resolve(idempotencyKey, MAX_KEY_LENGTH);
        if (key == null) {
            throw new ValidationException(
                "idempotency key must be 1-128 characters of letters, digits, '_', '-' or ':'");
        }
        Object tree;
        try {
            tree = transport.postJson(path, body, RequestOptions.withKey(key));
        } catch (LinkException e) {
            throw refusal(e);
        }
        Map<?, ?> m = tree == null ? Map.of() : WIRE.object(tree);
        if (!okResult.equals(WIRE.string(m, "result"))) {
            throw WIRE.invalid("result");
        }
        Map<?, ?> r = WIRE.optObject(m, "receipt");
        ReceiptRef ref = r == null ? null : ref(r);
        if (ref == null || ref.id().isEmpty()) {
            throw WIRE.invalid("receipt");
        }
        return ref;
    }

    /** Converts a non-2xx answer whose body carries a {@code result} code into a typed refusal. */
    private static LinkException refusal(LinkException e) {
        if (e.getClass() != ApiException.class) {
            return e;
        }
        ApiException api = (ApiException) e;
        byte[] raw = api.getBody();
        if (raw.length == 0) {
            return e;
        }
        Map<?, ?> m;
        try {
            Object tree = Json.parse(raw);
            if (!(tree instanceof Map)) {
                return e;
            }
            m = (Map<?, ?>) tree;
        } catch (JsonException ex) {
            return e;
        }
        Object resultValue = m.get("result");
        if (!(resultValue instanceof String) || ((String) resultValue).isEmpty()) {
            return e;
        }
        String result = (String) resultValue;
        ReceiptRef receipt = null;
        try {
            Map<?, ?> r = WIRE.optObject(m, "receipt");
            receipt = r == null ? null : ref(r);
        } catch (InvalidResponseException ex) {
            receipt = null;
        }
        return refusalFor(api, result, receipt);
    }

    private static ReceiptResultException refusalFor(ApiException api, String result, ReceiptRef receipt) {
        String shortCode = null;
        for (String prefix : PREFIXES) {
            if (result.startsWith(prefix) && result.length() > prefix.length()) {
                shortCode = result.substring(prefix.length());
            }
        }
        int status = api.getStatusCode();
        String requestId = api.getRequestId();
        byte[] body = api.getBody();
        String message = (shortCode == null ? null : MESSAGES.get(shortCode));
        if (message == null) {
            return new ReceiptResultException(status, shortCode == null ? result : shortCode,
                "receipts refusal " + result, requestId, body, result, receipt);
        }
        message = message + " (" + result + ")";
        switch (shortCode) {
            case "IDEMPOTENCY_CONFLICT":
                return new ReceiptIdempotencyConflictException(status, message, requestId, body, result, receipt);
            case "RECIPIENT_NOT_FOUND":
                return new RecipientNotFoundException(status, message, requestId, body, result, receipt);
            case "RECIPIENT_LIMIT":
                return new RecipientLimitException(status, message, requestId, body, result, receipt);
            case "MERCHANT_NOT_ENABLED":
                return new MerchantNotEnabledException(status, message, requestId, body, result, receipt);
            case "PHONE_SEND_NOT_ALLOWED":
                return new PhoneSendNotAllowedException(status, message, requestId, body, result, receipt);
            case "MINIAPP_NOT_IN_PROJECT":
                return new MiniappNotInProjectException(status, message, requestId, body, result, receipt);
            case "INVALID_TOTALS":
                return new InvalidTotalsException(status, message, requestId, body, result, receipt);
            case "REF_NOT_FOUND":
                return new RefNotFoundException(status, message, requestId, body, result, receipt);
            case "REFUND_EXCEEDS_TOTAL":
                return new RefundExceedsTotalException(status, message, requestId, body, result, receipt);
            case "SENDER_NOT_READY":
                return new SenderNotReadyException(status, message, requestId, body, result, receipt);
            case "NOT_FOUND":
                return new ReceiptNotFoundException(status, message, requestId, body, result, receipt);
            case "NOT_INVOICE":
                return new NotInvoiceException(status, message, requestId, body, result, receipt);
            default:
                return new InvoiceClosedException(status, message, requestId, body, result, receipt);
        }
    }

    private static Map<String, Object> invoiceRef(String receiptId, String externalId) {
        boolean hasId = !isEmpty(receiptId);
        boolean hasExternal = !isEmpty(externalId);
        if (hasId == hasExternal) {
            throw new ValidationException("invalid receipts request: set exactly one of receiptId or externalId");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        if (hasId) {
            body.put("receipt_id", receiptId);
        } else {
            body.put("external_id", externalId);
        }
        return body;
    }

    private static Map<String, Object> payment(PaymentInfo p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("method", p.method() == null ? PaymentMethod.UNSPECIFIED.value() : p.method().value());
        putIfSet(m, "label", p.label());
        return m;
    }

    private static ReceiptRef ref(Map<?, ?> r) {
        return new ReceiptRef(WIRE.string(r, "id"), WIRE.string(r, "number"), kind(r), WIRE.string(r, "state"),
            WIRE.uint32(r, "revision"), WIRE.string(r, "delivery_status"), WIRE.string(r, "verify_url"),
            WIRE.optTime(r, "issued_at"));
    }

    private static Receipt receipt(Map<?, ?> r) {
        List<Line> lines = new ArrayList<>();
        for (Object item : WIRE.array(r, "lines")) {
            Map<?, ?> l = WIRE.object(item);
            lines.add(new Line(WIRE.string(l, "name"), WIRE.string(l, "pack"), WIRE.number(l, "qty"),
                WIRE.int64(l, "unit_price"), WIRE.int64(l, "amount")));
        }
        return new Receipt(WIRE.string(r, "id"), WIRE.string(r, "external_id"), WIRE.string(r, "number"), kind(r),
            WIRE.string(r, "state"), WIRE.uint32(r, "revision"), WIRE.string(r, "delivery_status"),
            WIRE.string(r, "delivery_error"), WIRE.string(r, "verify_url"), WIRE.optTime(r, "issued_at"),
            WIRE.string(r, "currency"), WIRE.int64(r, "total"), WIRE.int64(r, "refunded_total"),
            WIRE.optTime(r, "due_at"), WIRE.optTime(r, "paid_at"), lines);
    }

    private static ReceiptKind kind(Map<?, ?> r) {
        String value = WIRE.string(r, "kind");
        return value.isEmpty() ? ReceiptKind.UNSPECIFIED : ReceiptKind.of(value);
    }

    private static void putIfSet(Map<String, Object> m, String key, String value) {
        if (!isEmpty(value)) {
            m.put(key, value);
        }
    }

    private static boolean isEmpty(String s) {
        return s == null || s.isEmpty();
    }

    private static String str(String s) {
        return s == null ? "" : s;
    }
}
