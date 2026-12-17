package me.linkmessenger.console.login;

/**
 * Fresh Login user data, limited to the scopes the user granted. Optional fields are {@code null} when absent.
 *
 * @param sub the user subject, never empty
 * @param name the display name, or {@code null}
 * @param preferredUsername the username, or {@code null}
 * @param picture the avatar URL, or {@code null}
 * @param phoneNumber the E.164 phone, or {@code null} when not authorized; do not log it
 * @param phoneNumberVerified whether the phone is verified, or {@code null} when unknown (always {@code null}
 *     without a phone)
 */
public record LoginUserInfo(String sub, String name, String preferredUsername, String picture, String phoneNumber,
        Boolean phoneNumberVerified) {
}
