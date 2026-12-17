package me.linkmessenger.console.internal;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Ed25519 keys and signatures using the JDK provider. */
public final class Ed25519 {
    /** DER prefix of an X.509 SubjectPublicKeyInfo for a raw 32-byte Ed25519 key. */
    private static final byte[] SPKI_PREFIX = {
        0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x03, 0x21, 0x00,
    };
    private static final Pattern PEM = Pattern.compile(
        "-----BEGIN ([A-Z0-9 ]+)-----\\s*([A-Za-z0-9+/=\\s]+?)\\s*-----END \\1-----");

    private Ed25519() {
    }

    /**
     * Parses a PEM-encoded PKCS#8 Ed25519 private key. Error messages never contain key material.
     *
     * @param pem the PEM text
     * @return the private key
     * @throws IllegalArgumentException with a safe message when the key is invalid
     */
    public static PrivateKey parsePrivateKeyPem(String pem) {
        if (pem == null) {
            throw new IllegalArgumentException("credentials private_key is not valid PEM");
        }
        Matcher m = PEM.matcher(pem.trim());
        if (!m.find()) {
            throw new IllegalArgumentException("credentials private_key is not valid PEM");
        }
        byte[] der;
        try {
            der = Base64.getMimeDecoder().decode(m.group(2));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("credentials private_key is not valid PEM");
        }
        try {
            return KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException | RuntimeException e) {
            throw new IllegalArgumentException("credentials private_key must be a PKCS#8 Ed25519 key");
        }
    }

    /**
     * Builds a public key from the raw 32-byte JWK {@code x} value.
     *
     * @param raw the raw public key
     * @return the public key
     * @throws GeneralSecurityException if the key is invalid
     */
    public static PublicKey publicKeyFromRaw(byte[] raw) throws GeneralSecurityException {
        if (raw == null || raw.length != 32) {
            throw new GeneralSecurityException("Ed25519 public key must be 32 bytes");
        }
        byte[] spki = new byte[SPKI_PREFIX.length + 32];
        System.arraycopy(SPKI_PREFIX, 0, spki, 0, SPKI_PREFIX.length);
        System.arraycopy(raw, 0, spki, SPKI_PREFIX.length, 32);
        return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(spki));
    }

    /**
     * Signs a message.
     *
     * @param key the private key
     * @param message the message
     * @return the 64-byte signature
     * @throws GeneralSecurityException if signing fails
     */
    public static byte[] sign(PrivateKey key, byte[] message) throws GeneralSecurityException {
        Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(key);
        signature.update(message);
        return signature.sign();
    }

    /**
     * Verifies a signature.
     *
     * @param key the public key
     * @param message the signed message
     * @param sig the signature
     * @return whether the signature is valid
     */
    public static boolean verify(PublicKey key, byte[] message, byte[] sig) {
        try {
            Signature signature = Signature.getInstance("Ed25519");
            signature.initVerify(key);
            signature.update(message);
            return signature.verify(sig);
        } catch (GeneralSecurityException | RuntimeException e) {
            return false;
        }
    }

    /**
     * Builds a compact EdDSA JWS with the header {@code {"alg":"EdDSA","typ":"JWT"}}.
     *
     * @param key the signing key
     * @param claims the claims object
     * @return the compact JWT
     * @throws GeneralSecurityException if signing fails
     */
    public static String signJwt(PrivateKey key, Object claims) throws GeneralSecurityException {
        String header = Base64Url.encode("{\"alg\":\"EdDSA\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String input = header + "." + Base64Url.encode(Json.writeBytes(claims));
        byte[] sig = sign(key, input.getBytes(StandardCharsets.US_ASCII));
        return input + "." + Base64Url.encode(sig);
    }
}
