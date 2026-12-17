package me.linkmessenger.console.miniapps;

/**
 * Fresh Mini App user data, limited to what the user currently authorizes.
 *
 * @param sub the user subject, never empty
 * @param profile the profile, or {@code null}
 * @param phoneNumber the E.164 phone, or {@code null} when not authorized; do not log it
 * @param phoneNumberVerified whether the phone is verified, or {@code null} when unknown (always {@code null}
 *     without a phone)
 */
public record MiniAppUserInfo(String sub, MiniAppProfile profile, String phoneNumber, Boolean phoneNumberVerified) {
}
