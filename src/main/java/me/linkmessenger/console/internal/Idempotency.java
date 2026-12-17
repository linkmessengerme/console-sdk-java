package me.linkmessenger.console.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.UUID;
import java.util.regex.Pattern;

/** Idempotency keys accepted by the gateway. */
public final class Idempotency {
    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9_\\-:]{1,255}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private Idempotency() {
    }

    /**
     * Generates a random UUIDv4 key from a cryptographic RNG.
     *
     * @return the key, for example {@code 0b6c1d36-9a4e-4d3c-8f55-0a5b1f7a2c10}
     */
    public static String newKey() {
        byte[] b = new byte[16];
        RANDOM.nextBytes(b);
        b[6] = (byte) ((b[6] & 0x0f) | 0x40);
        b[8] = (byte) ((b[8] & 0x3f) | 0x80);
        long msb = 0;
        long lsb = 0;
        for (int i = 0; i < 8; i++) {
            msb = (msb << 8) | (b[i] & 0xff);
            lsb = (lsb << 8) | (b[i + 8] & 0xff);
        }
        return new UUID(msb, lsb).toString();
    }

    /**
     * Checks a key against {@code ^[A-Za-z0-9_\-:]{1,255}$} after trimming.
     *
     * @param key the key
     * @return whether the key is valid
     */
    public static boolean isValid(String key) {
        return key != null && KEY.matcher(key.trim()).matches();
    }

    /**
     * Resolves the key of a call: a blank or missing key is generated, a given key is trimmed and validated.
     *
     * @param key the caller's key, may be {@code null}
     * @param maxLength the maximum length accepted by the route
     * @return the key to send, or {@code null} when the given key is invalid
     */
    public static String resolve(String key, int maxLength) {
        String trimmed = key == null ? "" : key.trim();
        if (trimmed.isEmpty()) {
            return newKey();
        }
        if (trimmed.length() > maxLength || !isValid(trimmed)) {
            return null;
        }
        return trimmed;
    }

    /**
     * Derives a deterministic key from an external id: {@code ext-} plus the first 40 lowercase hex characters
     * of the SHA-256 of the UTF-8 external id.
     *
     * @param externalId the caller's id of the object
     * @return the key, for example {@code ext-3bf8b157c4238eefe5ae4a66eca81c6b887d4dce} for {@code order-42}
     */
    public static String fromExternalId(String externalId) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(externalId.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("ext-");
            for (int i = 0; i < 20; i++) {
                sb.append(String.format("%02x", digest[i] & 0xff));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
