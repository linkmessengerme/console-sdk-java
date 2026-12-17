package me.linkmessenger.console.internal;

import java.util.Base64;
import java.util.regex.Pattern;

/** Unpadded base64url helpers. */
public final class Base64Url {
    private static final Pattern ALPHABET = Pattern.compile("^[A-Za-z0-9_-]*$");

    private Base64Url() {
    }

    /**
     * Encodes without padding.
     *
     * @param bytes the bytes
     * @return the unpadded base64url text
     */
    public static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Decodes unpadded base64url.
     *
     * @param text the text
     * @return the bytes, or {@code null} when the text is not unpadded base64url
     */
    public static byte[] decode(String text) {
        if (text == null || !ALPHABET.matcher(text).matches() || text.length() % 4 == 1) {
            return null;
        }
        try {
            return Base64.getUrlDecoder().decode(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Decodes canonical unpadded base64url: unused trailing bits must be zero.
     *
     * @param text the text
     * @return the bytes, or {@code null} when the text is not canonical
     */
    public static byte[] decodeStrict(String text) {
        byte[] bytes = decode(text);
        if (bytes == null || !encode(bytes).equals(text)) {
            return null;
        }
        return bytes;
    }
}
