package me.linkmessenger.console.otp;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import me.linkmessenger.console.ValidationException;
import me.linkmessenger.console.internal.Idempotency;
import me.linkmessenger.console.internal.RequestOptions;
import me.linkmessenger.console.internal.Transport;
import me.linkmessenger.console.internal.Wire;

/** OTP delivery ({@code POST /sdk/v1/otp/send}, scope {@code otp}). Obtain it from {@code LinkClient.otp()}. */
public final class OtpService {
    private static final Pattern PHONE_WITH_PLUS = Pattern.compile("^\\+[1-9][0-9]{7,14}$");
    private static final Pattern PHONE_DIGITS = Pattern.compile("^[1-9][0-9]{7,14}$");
    private static final Pattern CODE = Pattern.compile("^[A-Za-z0-9]{4,10}$");
    private static final Wire WIRE = new Wire("invalid OTP response");

    private final Transport transport;

    /**
     * Internal: use {@code LinkClient.otp()}.
     *
     * @param transport the {@code otp} scope transport
     */
    public OtpService(Transport transport) {
        this.transport = transport;
    }

    /**
     * Sends an OTP with a generated idempotency key (reused across internal retries).
     *
     * @param request the request
     * @return the delivery result
     * @throws ValidationException when the phone or code is invalid (before any I/O)
     */
    public SendOtpResponse send(SendOtpRequest request) {
        return send(request, null);
    }

    /**
     * Sends an OTP. Pass a stable business key, such as {@code signup:user-123:attempt-1}, so a retry after a
     * lost response does not send a second message.
     *
     * @param request the request
     * @param idempotencyKey 1-255 letters, digits, {@code _}, {@code -} or {@code :}; {@code null} or blank
     *     generates one
     * @return the delivery result
     * @throws ValidationException when the phone, code or key is invalid (before any I/O)
     */
    public SendOtpResponse send(SendOtpRequest request, String idempotencyKey) {
        if (request == null) {
            throw new ValidationException("request is required");
        }
        String phone = normalizePhone(request.getPhone());
        String code = request.getCode() == null ? "" : request.getCode().trim();
        if (!CODE.matcher(code).matches()) {
            throw new ValidationException("code must be 4-10 latin letters or digits");
        }
        String key = Idempotency.resolve(idempotencyKey, 255);
        if (key == null) {
            throw new ValidationException("idempotency key must be 1-255 characters and contain only letters, "
                + "digits, underscore, dash or colon");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("phone", phone);
        body.put("code", code);
        String locale = trim(request.getLocale());
        if (!locale.isEmpty()) {
            body.put("locale", locale);
        }
        String templateId = trim(request.getTemplateId());
        if (!templateId.isEmpty()) {
            body.put("template_id", templateId);
        }
        if (!request.getVariables().isEmpty()) {
            body.put("variables", request.getVariables());
        }
        Object tree = transport.postJson("/sdk/v1/otp/send", body, RequestOptions.withKey(key));
        Map<?, ?> m = tree == null ? Map.of() : WIRE.object(tree);
        String responsePhone = WIRE.string(m, "phone");
        return new SendOtpResponse(WIRE.string(m, "request_id"), responsePhone.isEmpty() ? phone : responsePhone,
            WIRE.string(m, "status"), emptyToNull(WIRE.string(m, "template_used")),
            emptyToNull(WIRE.string(m, "locale_used")));
    }

    static String normalizePhone(String raw) {
        String phone = trim(raw);
        if (PHONE_WITH_PLUS.matcher(phone).matches()) {
            return phone;
        }
        if (PHONE_DIGITS.matcher(phone).matches()) {
            return "+" + phone;
        }
        throw new ValidationException("phone must contain 8-15 digits and may start with +");
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static String emptyToNull(String s) {
        return s.isEmpty() ? null : s;
    }
}
