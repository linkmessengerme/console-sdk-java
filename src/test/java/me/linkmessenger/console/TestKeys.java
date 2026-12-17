package me.linkmessenger.console;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import me.linkmessenger.console.internal.Base64Url;
import me.linkmessenger.console.internal.Ed25519;
import me.linkmessenger.console.internal.Json;

/** Ed25519 test keys and JWT signing. */
public final class TestKeys {
    /** The test OAuth client id. */
    public static final String CLIENT_ID = "lk_client_test01";

    private final KeyPair pair;

    private TestKeys(KeyPair pair) {
        this.pair = pair;
    }

    /**
     * Generates a fresh key pair.
     *
     * @return the keys
     */
    public static TestKeys generate() {
        try {
            return new TestKeys(KeyPairGenerator.getInstance("Ed25519").generateKeyPair());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Returns the key pair.
     *
     * @return the pair
     */
    public KeyPair pair() {
        return pair;
    }

    /**
     * Returns the private key as PKCS#8 PEM.
     *
     * @return the PEM text
     */
    public String privatePem() {
        String b64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
            .encodeToString(pair.getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + b64 + "\n-----END PRIVATE KEY-----\n";
    }

    /**
     * Returns the raw 32-byte public key as base64url (a JWK {@code x}).
     *
     * @return the JWK x value
     */
    public String jwkX() {
        byte[] spki = pair.getPublic().getEncoded();
        return Base64Url.encode(Arrays.copyOfRange(spki, spki.length - 32, spki.length));
    }

    /**
     * Signs a JWT with arbitrary header and claims.
     *
     * @param header the header object
     * @param claims the claims object
     * @return the compact JWT
     */
    public String jwt(Map<String, Object> header, Map<String, Object> claims) {
        String input = Base64Url.encode(Json.writeBytes(header)) + "." + Base64Url.encode(Json.writeBytes(claims));
        try {
            return input + "." + Base64Url.encode(Ed25519.sign(pair.getPrivate(),
                input.getBytes(StandardCharsets.US_ASCII)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Builds a key-file JSON for a base URL.
     *
     * @param baseUrl the api_base_url
     * @param environment the environment
     * @return the JSON
     */
    public String keyFile(String baseUrl, String environment) {
        return "{\"type\":\"link_oauth_client\",\"client_id\":\"" + CLIENT_ID + "\",\"private_key\":"
            + Json.write(privatePem()) + ",\"api_base_url\":\"" + baseUrl + "\",\"environment\":\"" + environment
            + "\",\"project_id\":\"11111111-1111-1111-1111-111111111111\"}";
    }
}
