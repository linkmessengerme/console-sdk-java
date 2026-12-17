package me.linkmessenger.console.otp;

/**
 * Supported locales (ISO 639-1) of the OTP message text. When no locale is set, Link detects it from the phone
 * country code.
 */
public final class OtpLocale {
    /** Russian. */
    public static final String RUSSIAN = "ru";
    /** English. */
    public static final String ENGLISH = "en";
    /** Kazakh. */
    public static final String KAZAKH = "kk";
    /** Uzbek. */
    public static final String UZBEK = "uz";

    private OtpLocale() {
    }
}
