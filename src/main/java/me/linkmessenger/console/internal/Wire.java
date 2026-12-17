package me.linkmessenger.console.internal;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import me.linkmessenger.console.InvalidResponseException;

/**
 * Typed reads of decoded JSON response objects, with ProtoJSON semantics: an absent or {@code null} field has its
 * zero value; a field of the wrong type is an {@link InvalidResponseException}.
 */
public final class Wire {
    private static final Pattern INT64 = Pattern.compile("^-?(0|[1-9][0-9]*)$");

    private final String context;

    /**
     * Creates a reader.
     *
     * @param context the message of thrown exceptions, for example {@code invalid payments response}
     */
    public Wire(String context) {
        this.context = context;
    }

    /**
     * Fails with the context message.
     *
     * @param field the field name, or {@code null}
     * @return the exception to throw
     */
    public InvalidResponseException invalid(String field) {
        return new InvalidResponseException(field == null ? context : context + ": field " + field);
    }

    /**
     * Requires an object.
     *
     * @param value the value
     * @return the object
     */
    public Map<?, ?> object(Object value) {
        if (!(value instanceof Map)) {
            throw invalid(null);
        }
        return (Map<?, ?>) value;
    }

    /**
     * An optional nested object.
     *
     * @param m the parent
     * @param key the field
     * @return the object, or {@code null} when absent
     */
    public Map<?, ?> optObject(Map<?, ?> m, String key) {
        Object value = m.get(key);
        if (value == null) {
            return null;
        }
        if (!(value instanceof Map)) {
            throw invalid(key);
        }
        return (Map<?, ?>) value;
    }

    /**
     * An array; absent means empty.
     *
     * @param m the parent
     * @param key the field
     * @return the list
     */
    public List<?> array(Map<?, ?> m, String key) {
        Object value = m.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List)) {
            throw invalid(key);
        }
        return (List<?>) value;
    }

    /**
     * A string; absent means empty.
     *
     * @param m the object
     * @param key the field
     * @return the string
     */
    public String string(Map<?, ?> m, String key) {
        String value = optString(m, key);
        return value == null ? "" : value;
    }

    /**
     * An optional string.
     *
     * @param m the object
     * @param key the field
     * @return the string, or {@code null} when absent
     */
    public String optString(Map<?, ?> m, String key) {
        Object value = m.get(key);
        if (value == null) {
            return null;
        }
        if (!(value instanceof String)) {
            throw invalid(key);
        }
        return (String) value;
    }

    /**
     * A boolean; absent means {@code false}.
     *
     * @param m the object
     * @param key the field
     * @return the value
     */
    public boolean bool(Map<?, ?> m, String key) {
        Boolean value = optBool(m, key);
        return value != null && value;
    }

    /**
     * An optional boolean.
     *
     * @param m the object
     * @param key the field
     * @return the value, or {@code null} when absent
     */
    public Boolean optBool(Map<?, ?> m, String key) {
        Object value = m.get(key);
        if (value == null) {
            return null;
        }
        if (!(value instanceof Boolean)) {
            throw invalid(key);
        }
        return (Boolean) value;
    }

    /**
     * An int64 sent as a decimal string (a JSON integer is tolerated); absent means 0.
     *
     * @param m the object
     * @param key the field
     * @return the value
     */
    public long int64(Map<?, ?> m, String key) {
        Object value = m.get(key);
        if (value == null) {
            return 0;
        }
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof String && INT64.matcher((String) value).matches()) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException e) {
                throw invalid(key);
            }
        }
        throw invalid(key);
    }

    /**
     * A uint32 JSON number; absent means 0.
     *
     * @param m the object
     * @param key the field
     * @return the value
     */
    public long uint32(Map<?, ?> m, String key) {
        Object value = m.get(key);
        if (value == null) {
            return 0;
        }
        if (value instanceof Long && (Long) value >= 0 && (Long) value <= 0xFFFFFFFFL) {
            return (Long) value;
        }
        throw invalid(key);
    }

    /**
     * A JSON number as double; absent means 0.
     *
     * @param m the object
     * @param key the field
     * @return the value
     */
    public double number(Map<?, ?> m, String key) {
        Object value = m.get(key);
        if (value == null) {
            return 0;
        }
        if (value instanceof Long || value instanceof BigInteger || value instanceof BigDecimal) {
            double d = ((Number) value).doubleValue();
            if (Double.isInfinite(d)) {
                throw invalid(key);
            }
            return d;
        }
        throw invalid(key);
    }

    /**
     * An optional RFC 3339 timestamp (up to nanosecond precision).
     *
     * @param m the object
     * @param key the field
     * @return the instant, or {@code null} when absent
     */
    public Instant optTime(Map<?, ?> m, String key) {
        String value = optString(m, key);
        if (value == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant();
        } catch (DateTimeParseException e) {
            throw invalid(key);
        }
    }

    /**
     * Formats an instant as RFC 3339 in UTC.
     *
     * @param instant the instant
     * @return the text, for example {@code 2026-10-28T00:00:00.123456789Z}
     */
    public static String formatTime(Instant instant) {
        return DateTimeFormatter.ISO_INSTANT.format(instant);
    }
}
