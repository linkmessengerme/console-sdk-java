package me.linkmessenger.console.internal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Base64;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class Ed25519Test {
    // RFC 8032, section 7.1, TEST 1.
    private static final String SEED = "9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60";
    private static final String PUBLIC = "d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a";
    private static final String SIGNATURE = "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155"
        + "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b";

    @Test
    void parsesOpenSslStylePkcs8AndMatchesRfc8032() throws Exception {
        // PKCS#8 v0 as written by Go x509.MarshalPKCS8PrivateKey and OpenSSL.
        byte[] der = HexFormat.of().parseHex("302e020100300506032b657004220420" + SEED);
        String pem = "-----BEGIN PRIVATE KEY-----\n" + Base64.getEncoder().encodeToString(der)
            + "\n-----END PRIVATE KEY-----\n";
        PrivateKey key = Ed25519.parsePrivateKeyPem(pem);
        assertArrayEquals(HexFormat.of().parseHex(SIGNATURE), Ed25519.sign(key, new byte[0]));
        PublicKey pub = Ed25519.publicKeyFromRaw(HexFormat.of().parseHex(PUBLIC));
        assertTrue(Ed25519.verify(pub, new byte[0], HexFormat.of().parseHex(SIGNATURE)));
        assertFalse(Ed25519.verify(pub, new byte[] {1}, HexFormat.of().parseHex(SIGNATURE)));
    }

    @Test
    void strictBase64Url() {
        String x = Base64Url.encode(HexFormat.of().parseHex(PUBLIC));
        assertEquals(43, x.length());
        assertArrayEquals(HexFormat.of().parseHex(PUBLIC), Base64Url.decodeStrict(x));
        // Same bytes with non-zero unused trailing bits.
        char last = x.charAt(42);
        String noncanonical = x.substring(0, 42) + (char) (last + 1);
        assertNull(Base64Url.decodeStrict(noncanonical));
        assertNull(Base64Url.decodeStrict(x + "="));
        assertNull(Base64Url.decodeStrict("bad"));
        assertNull(Base64Url.decode("a+b/"));
    }
}
