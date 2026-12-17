package me.linkmessenger.console.internal;

import java.net.http.HttpHeaders;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.AuthenticationException;
import me.linkmessenger.console.IdempotencyException;
import me.linkmessenger.console.RateLimitException;

/** Maps non-2xx answers to {@link ApiException} classes. */
public final class ErrorDecoder {
    /** OTP: the bearer is invalid or expired. */
    public static final String INVALID_TOKEN = "INVALID_TOKEN";
    /** OTP: the token lacks the scope. */
    public static final String INSUFFICIENT_SCOPE = "INSUFFICIENT_SCOPE";
    /** The idempotency key was reused or is in progress. */
    public static final String IDEMPOTENCY_KEY_CONFLICT = "IDEMPOTENCY_KEY_CONFLICT";
    /** OTP: rate limited. */
    public static final String TOO_MANY_REQUESTS = "TOO_MANY_REQUESTS";

    private ErrorDecoder() {
    }

    /**
     * Decodes an error answer: first the OTP envelope {@code {"error":{"code","message","details"}}}, then a
     * ProtoJSON {@code common.v1.ApiError}; the class is chosen by the code.
     *
     * @param status the HTTP status
     * @param headers the response headers
     * @param body the response body (at most 1 MiB)
     * @return the exception to throw
     */
    public static ApiException decode(int status, HttpHeaders headers, byte[] body) {
        String code = null;
        String message = StatusText.of(status);
        Map<String, Object> details = null;
        String requestId = headers.firstValue("X-Request-Id").orElse("");
        Object tree = null;
        try {
            tree = body.length == 0 ? null : Json.parse(body);
        } catch (JsonException e) {
            tree = null;
        }
        Map<?, ?> envelope = otpEnvelope(tree);
        if (envelope != null) {
            code = (String) envelope.get("code");
            Object msg = envelope.get("message");
            message = msg == null ? "" : (String) msg;
            details = copyObject(envelope.get("details"));
        } else {
            Map<?, ?> proto = protoError(tree);
            if (proto != null) {
                code = (String) proto.get("code");
                Object detail = proto.get("detail");
                if (detail instanceof String && !((String) detail).isEmpty()) {
                    message = (String) detail;
                }
                if (requestId.isEmpty() && proto.get("request_id") instanceof String) {
                    requestId = (String) proto.get("request_id");
                }
                details = new LinkedHashMap<>();
                Object traceId = proto.get("trace_id");
                if (traceId instanceof String && !((String) traceId).isEmpty()) {
                    details.put("trace_id", traceId);
                }
                if (proto.get("field_violations") != null) {
                    details.put("field_violations", proto.get("field_violations"));
                }
                if (proto.get("rate_limit") != null) {
                    details.put("rate_limit", proto.get("rate_limit"));
                }
            }
        }
        String c = code == null ? "" : code;
        switch (c) {
            case INVALID_TOKEN:
            case INSUFFICIENT_SCOPE:
            case "ERROR_CODE_UNAUTHENTICATED":
            case "ERROR_CODE_PERMISSION_DENIED":
                return new AuthenticationException(status, code, message, details, requestId, body);
            case IDEMPOTENCY_KEY_CONFLICT:
                return new IdempotencyException(status, code, message, details, requestId, body);
            case TOO_MANY_REQUESTS:
            case "ERROR_CODE_RATE_LIMITED":
                return new RateLimitException(status, code, message, details, requestId, body,
                    headers.firstValue("Retry-After").orElse(null));
            default:
                return new ApiException(status, code, message, details, requestId, body);
        }
    }

    private static Map<?, ?> otpEnvelope(Object tree) {
        if (!(tree instanceof Map)) {
            return null;
        }
        Object error = ((Map<?, ?>) tree).get("error");
        if (!(error instanceof Map)) {
            return null;
        }
        Map<?, ?> e = (Map<?, ?>) error;
        Object code = e.get("code");
        Object message = e.get("message");
        Object details = e.get("details");
        if (!(code instanceof String) || ((String) code).isEmpty()
                || (message != null && !(message instanceof String))
                || (details != null && !(details instanceof Map))) {
            return null;
        }
        return e;
    }

    private static Map<?, ?> protoError(Object tree) {
        if (!(tree instanceof Map)) {
            return null;
        }
        Map<?, ?> m = (Map<?, ?>) tree;
        Object code = m.get("code");
        if (!(code instanceof String) || ((String) code).isEmpty()) {
            return null;
        }
        for (String key : new String[] {"detail", "request_id", "trace_id"}) {
            if (m.get(key) != null && !(m.get(key) instanceof String)) {
                return null;
            }
        }
        Object violations = m.get("field_violations");
        if (violations != null) {
            if (!(violations instanceof List)) {
                return null;
            }
            for (Object item : (List<?>) violations) {
                if (!(item instanceof Map)) {
                    return null;
                }
            }
        }
        if (m.get("rate_limit") != null && !(m.get("rate_limit") instanceof Map)) {
            return null;
        }
        return m;
    }

    private static Map<String, Object> copyObject(Object value) {
        if (!(value instanceof Map)) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            out.put((String) entry.getKey(), entry.getValue());
        }
        return out;
    }
}
