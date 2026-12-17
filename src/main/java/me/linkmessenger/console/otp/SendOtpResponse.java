package me.linkmessenger.console.otp;

/**
 * The result of an OTP delivery request.
 *
 * @param requestId the Link request id
 * @param phone the normalized phone the code is sent to
 * @param status the delivery status, for example {@code queued}
 * @param templateUsed the template that rendered the message (a template id or {@code fallback}), or {@code null}
 * @param localeUsed the locale actually used, or {@code null}
 */
public record SendOtpResponse(String requestId, String phone, String status, String templateUsed,
        String localeUsed) {
}
