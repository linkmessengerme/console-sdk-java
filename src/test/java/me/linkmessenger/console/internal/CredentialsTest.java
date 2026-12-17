package me.linkmessenger.console.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import me.linkmessenger.console.ConfigException;
import me.linkmessenger.console.TestKeys;
import org.junit.jupiter.api.Test;

class CredentialsTest {
    private final TestKeys keys = TestKeys.generate();

    /** Builds a valid key-file; a {@code null} override deletes that field. */
    private byte[] keyFile(Map<String, Object> overrides) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "link_oauth_client");
        m.put("client_id", "lk_client_test01");
        m.put("private_key", keys.privatePem());
        m.put("api_base_url", "https://api-sdk.example.test");
        m.put("token_url", "https://api-sdk.example.test/oauth/v1/token");
        m.put("issuer", "https://api-sdk.example.test");
        m.put("environment", "live");
        m.put("project_id", "11111111-1111-1111-1111-111111111111");
        overrides.forEach((k, v) -> {
            if (v == null) {
                m.remove(k);
            } else {
                m.put(k, v);
            }
        });
        return Json.writeBytes(m);
    }

    private static Map<String, Object> without(String... fields) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String f : fields) {
            m.put(f, null);
        }
        return m;
    }

    @Test
    void loadsValidOAuthClientFile() {
        Credentials c = Credentials.loadJson(keyFile(Map.of()));
        assertEquals("lk_client_test01", c.clientId());
        assertEquals("https://api-sdk.example.test/oauth/v1/token", c.tokenUrl());
        assertEquals("https://api-sdk.example.test", c.issuer());
        assertEquals("live", c.environment());
        assertEquals("11111111-1111-1111-1111-111111111111", c.projectId());
        assertNotNull(c.privateKey());
    }

    @Test
    void derivesTokenUrlAndIssuer() {
        Credentials c = Credentials.loadJson(keyFile(Map.of("token_url", "", "issuer", "",
            "api_base_url", " https://api-sdk.example.test/ ")));
        assertEquals("https://api-sdk.example.test/oauth/v1/token", c.tokenUrl());
        assertEquals("https://api-sdk.example.test", c.issuer());
        Credentials missing = Credentials.loadJson(keyFile(without("token_url", "issuer")));
        assertEquals("https://api-sdk.example.test/oauth/v1/token", missing.tokenUrl());
    }

    @Test
    void rejectsWrongType() {
        assertThrows(ConfigException.class, () -> Credentials.loadJson(keyFile(Map.of("type", "service_key"))));
    }

    @Test
    void rejectsMissingClientId() {
        assertThrows(ConfigException.class, () -> Credentials.loadJson(keyFile(without("client_id"))));
    }

    @Test
    void requiresApiBaseUrl() {
        assertThrows(ConfigException.class,
            () -> Credentials.loadJson(keyFile(without("api_base_url", "token_url", "issuer"))));
    }

    @Test
    void rejectsBadUrls() {
        for (String url : new String[] {"ftp://api.example.test", "https://", "https://api.example.test/#frag",
            "not a url"}) {
            assertThrows(ConfigException.class, () -> Credentials.loadJson(keyFile(Map.of("api_base_url", url))), url);
        }
    }

    @Test
    void urlErrorsMatchGoUrlParse() {
        String[][] cases = {
            {"https://", "credentials api_base_url host is required"},
            {"http://:8080", "credentials api_base_url host is required"},
            {"http://user@:8080", "credentials api_base_url host is required"},
            {"http:api.example.test", "credentials api_base_url host is required"},
            {"https://api.example.test:80a", "credentials api_base_url is invalid"},
            {"https://api.example.test/#frag", "credentials api_base_url must not include a fragment"},
            {"ftp://api.example.test", "credentials api_base_url must use http or https"},
        };
        for (String[] c : cases) {
            ConfigException e = assertThrows(ConfigException.class,
                () -> Credentials.loadJson(keyFile(Map.of("api_base_url", c[0], "token_url", "", "issuer", ""))),
                c[0]);
            assertEquals(c[1], e.getMessage(), c[0]);
        }
        // Accepted by Go url.Parse and usable by java.net.http.
        for (String url : new String[] {"https://user:pass@api.example.test", "http://[::1]:8080",
            "HTTPS://API.example.test:8443/base", "http://api-gw.internal:8080"}) {
            assertEquals(url, Credentials.loadJson(keyFile(Map.of("api_base_url", url, "token_url", "",
                "issuer", ""))).apiBaseUrl(), url);
        }
    }

    @Test
    void underscoreHostIsRejectedWithItsOwnMessage() throws Exception {
        // Go url.Parse accepts "sdk_api_gw", but java.net.http cannot send to it: the request builder rejects the
        // URI, so the SDK fails at build time with a precise message instead of on every request.
        assertThrows(IllegalArgumentException.class,
            () -> java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://sdk_api_gw:8080/oauth/v1/token")));
        for (String field : new String[] {"api_base_url", "token_url"}) {
            Map<String, Object> override = field.equals("api_base_url")
                ? Map.of("api_base_url", "http://sdk_api_gw:8080", "token_url", "", "issuer", "")
                : Map.of("token_url", "http://sdk_api_gw:8080/oauth/v1/token");
            ConfigException e = assertThrows(ConfigException.class, () -> Credentials.loadJson(keyFile(override)));
            assertTrue(e.getMessage().startsWith("credentials " + field + " host name is not supported by "
                + "java.net.http"), e.getMessage());
            assertTrue(e.getMessage().contains("'_'"), e.getMessage());
        }
        assertThrows(ConfigException.class,
            () -> Credentials.fromClientKey("lk_client_test01", keys.privatePem(), "http://sdk_api_gw:8080"));
    }

    @Test
    void rejectsBadPrivateKeyWithoutLeaking() {
        String bad = "totally-not-a-pem-private-key";
        ConfigException e = assertThrows(ConfigException.class,
            () -> Credentials.loadJson(keyFile(Map.of("private_key", bad))));
        assertFalse(e.getMessage().contains(bad));
        String rsaLike = "-----BEGIN PRIVATE KEY-----\nMIIBVAIBADANBgkqhkiG9w0BAQEFAASCAT4wggE6AgEAAkEA\n"
            + "-----END PRIVATE KEY-----";
        ConfigException wrong = assertThrows(ConfigException.class,
            () -> Credentials.loadJson(keyFile(Map.of("private_key", rsaLike))));
        assertFalse(wrong.getMessage().contains("MIIB"));
    }

    @Test
    void rejectsMalformedJsonWithoutEchoingIt() {
        String secret = "{\"private_key\":\"SECRET-MATERIAL\"";
        ConfigException e = assertThrows(ConfigException.class,
            () -> Credentials.loadJson(secret.getBytes(StandardCharsets.UTF_8)));
        assertFalse(e.getMessage().contains("SECRET"));
        assertThrows(ConfigException.class, () -> Credentials.loadJson("[]".getBytes(StandardCharsets.UTF_8)));
        assertThrows(ConfigException.class, () -> Credentials.loadJson(keyFile(Map.of("client_id", 7L))));
    }

    @Test
    void programmaticCredentialsDeriveUrls() {
        Credentials c = Credentials.fromClientKey(" lk_client_test01 ", keys.privatePem(), "https://api.example.test");
        assertEquals("lk_client_test01", c.clientId());
        assertEquals("https://api.example.test/oauth/v1/token", c.tokenUrl());
        assertEquals("https://api.example.test", c.issuer());
        assertThrows(ConfigException.class, () -> Credentials.fromClientKey("", keys.privatePem(), "https://a.test"));
        Credentials moved = c.withBaseUrl("https://eu.api.example.test");
        assertEquals("https://eu.api.example.test/oauth/v1/token", moved.tokenUrl());
        assertEquals("https://api.example.test", moved.issuer());
    }
}
