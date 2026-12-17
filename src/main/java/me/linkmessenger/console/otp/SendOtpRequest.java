package me.linkmessenger.console.otp;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An OTP delivery request. Immutable; create with {@link #builder()}.
 *
 * <pre>{@code
 * SendOtpRequest request = SendOtpRequest.builder()
 *     .phone("+85251234567")
 *     .code("123456")
 *     .locale(OtpLocale.ENGLISH)
 *     .build();
 * }</pre>
 */
public final class SendOtpRequest {
    private final String phone;
    private final String code;
    private final String locale;
    private final String templateId;
    private final Map<String, String> variables;

    private SendOtpRequest(Builder b) {
        this.phone = b.phone;
        this.code = b.code;
        this.locale = b.locale;
        this.templateId = b.templateId;
        this.variables = Collections.unmodifiableMap(new LinkedHashMap<>(b.variables));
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
     * Returns the phone as given.
     *
     * @return the phone, or {@code null}
     */
    public String getPhone() {
        return phone;
    }

    /**
     * Returns the code.
     *
     * @return the code, or {@code null}
     */
    public String getCode() {
        return code;
    }

    /**
     * Returns the locale.
     *
     * @return the ISO 639-1 locale, or {@code null} for auto-detection
     */
    public String getLocale() {
        return locale;
    }

    /**
     * Returns the template id.
     *
     * @return the template id, or {@code null} for the project default
     */
    public String getTemplateId() {
        return templateId;
    }

    /**
     * Returns the template variables.
     *
     * @return an unmodifiable map, empty when none
     */
    public Map<String, String> getVariables() {
        return variables;
    }

    /** Builds {@link SendOtpRequest}. Not thread-safe. */
    public static final class Builder {
        private String phone;
        private String code;
        private String locale;
        private String templateId;
        private final Map<String, String> variables = new LinkedHashMap<>();

        Builder() {
        }

        /**
         * Sets the phone: {@code +} and 8-15 digits, or the digits alone (a {@code +} is added). Required.
         *
         * @param phone the phone, for example {@code +85251234567}
         * @return this builder
         */
        public Builder phone(String phone) {
            this.phone = phone;
            return this;
        }

        /**
         * Sets the one-time code: 4-10 latin letters or digits. Required.
         *
         * @param code the code
         * @return this builder
         */
        public Builder code(String code) {
            this.code = code;
            return this;
        }

        /**
         * Sets the message locale, see {@link OtpLocale}. Optional.
         *
         * @param locale the ISO 639-1 code, or {@code null}
         * @return this builder
         */
        public Builder locale(String locale) {
            this.locale = locale;
            return this;
        }

        /**
         * Selects a message template. Optional.
         *
         * @param templateId the template id, or {@code null}
         * @return this builder
         */
        public Builder templateId(String templateId) {
            this.templateId = templateId;
            return this;
        }

        /**
         * Adds a template substitution such as {@code {{name}}}. {@code {{code}}} is filled from the code.
         *
         * @param name the variable name
         * @param value the value
         * @return this builder
         */
        public Builder variable(String name, String value) {
            this.variables.put(name, value);
            return this;
        }

        /**
         * Replaces all template substitutions.
         *
         * @param variables the variables, or {@code null} for none
         * @return this builder
         */
        public Builder variables(Map<String, String> variables) {
            this.variables.clear();
            if (variables != null) {
                this.variables.putAll(variables);
            }
            return this;
        }

        /**
         * Builds the request. Values are validated when it is sent.
         *
         * @return the request
         */
        public SendOtpRequest build() {
            return new SendOtpRequest(this);
        }
    }
}
