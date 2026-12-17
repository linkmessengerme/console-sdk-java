package me.linkmessenger.console;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import me.linkmessenger.console.FakeServer.Response;
import me.linkmessenger.console.internal.Base64Url;
import me.linkmessenger.console.internal.Json;
import me.linkmessenger.console.otp.SendOtpRequest;
import me.linkmessenger.console.payments.OrderStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

class ClientTest {
    private final FakeServer server = new FakeServer().token("tok");
    private final TestKeys keys = TestKeys.generate();

    @AfterEach
    void close() {
        server.close();
    }

    @Test
    void versionMatchesBuild() {
        assertEquals(System.getProperty("sdk.version"), LinkClient.VERSION);
    }

    @Test
    void fromFileExposesCredentialsInfoWithoutKey(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("link-oauth-client.json");
        Files.writeString(file, keys.keyFile(server.url(), "test"));
        LinkClient client = LinkClient.fromFile(file);
        CredentialsInfo info = client.credentialsInfo();
        assertEquals("link_oauth_client", info.type());
        assertEquals(TestKeys.CLIENT_ID, info.clientId());
        assertEquals("11111111-1111-1111-1111-111111111111", info.projectId());
        assertEquals("test", info.environment());
        assertEquals(server.url(), info.apiBaseUrl());
        assertFalse(info.toString().contains("PRIVATE"));
        assertFalse(client.toString().contains("PRIVATE"));
        assertThrows(ConfigException.class, () -> LinkClient.fromFile(dir.resolve("missing.json")));
    }

    @Test
    void baseUrlOverrideKeepsIssuer() throws Exception {
        server.on("/sdk/v1/otp/send", r -> Response.json(200, "{}"));
        String json = keys.keyFile("https://api.example.test", "live")
            .replace("}", ",\"issuer\":\"https://issuer.example.test\"}");
        LinkClient client = LinkClient.fromJson(json, ClientOptions.builder().baseUrl(server.url() + "/")
            .noRetries().timeout(Duration.ofSeconds(3)).build());
        client.otp().send(SendOtpRequest.builder().phone("+85251234567").code("1234").build());
        assertEquals(server.url(), client.credentialsInfo().apiBaseUrl());
        String assertion = server.requests("/oauth/v1/token").get(0).form().get("client_assertion");
        Map<?, ?> claims = (Map<?, ?>) Json.parse(Base64Url.decode(assertion.split("\\.")[1]));
        assertEquals("https://issuer.example.test", claims.get("aud"));
    }

    @Test
    void builderValidation() {
        assertThrows(ConfigException.class,
            () -> LinkClient.builder(TestKeys.CLIENT_ID, keys.privatePem(), "").build());
        assertThrows(ConfigException.class,
            () -> LinkClient.builder(TestKeys.CLIENT_ID, keys.privatePem(), null).build());
        assertThrows(ConfigException.class, () -> LinkClient.builder("", keys.privatePem(), server.url()).build());
        assertThrows(ConfigException.class, () -> LinkClient.builder(TestKeys.CLIENT_ID, "nope", server.url()).build());
        assertThrows(ConfigException.class, () -> ClientOptions.builder().timeout(Duration.ofSeconds(-1)));
        assertThrows(ConfigException.class, () -> LinkClient.fromJson("{}"));
        LinkClient c = LinkClient.builder(TestKeys.CLIENT_ID, keys.privatePem(), " " + server.url() + "/ ").build();
        assertEquals(server.url(), c.credentialsInfo().apiBaseUrl());
        assertEquals("", c.credentialsInfo().environment());
    }

    @Test
    void userAgentSuffixMustBePrintableAscii() {
        for (String bad : new String[] {"app/1\r\nX-Evil: 1", "app/1\nX", "app\r1", "app\u00001", "app\t1",
            "app\u007f1", "caf\u00e9/1", "app/\u0100"}) {
            ConfigException e = assertThrows(ConfigException.class,
                () -> TestSupport.builder(keys, server.url()).userAgentSuffix(bad).build(), bad);
            assertEquals("user agent suffix must contain only printable ASCII characters", e.getMessage());
            assertThrows(ConfigException.class, () -> ClientOptions.builder().userAgentSuffix(bad), bad);
        }
        server.on("/sdk/v1/otp/send", r -> Response.json(200, "{}"));
        LinkClient c = TestSupport.builder(keys, server.url()).userAgentSuffix(" my-shop/2.1 (build 7) ").build();
        c.otp().send(SendOtpRequest.builder().phone("+85251234567").code("1234").build());
        assertEquals("link-console-sdk-java/" + LinkClient.VERSION + " my-shop/2.1 (build 7)",
            server.requests("/sdk/v1/otp/send").get(0).header("User-Agent"));
    }

    @Test
    void underscoreHostFailsAtBuildTime() {
        String base = "http://sdk_api_gw:8080";
        List<Executable> builds = List.of(
            () -> LinkClient.builder(TestKeys.CLIENT_ID, keys.privatePem(), base).build(),
            () -> LinkClient.fromJson(keys.keyFile(base, "test")),
            () -> LinkClient.fromJson(keys.keyFile(server.url(), "test"), ClientOptions.builder().baseUrl(base)
                .build()));
        for (Executable build : builds) {
            ConfigException e = assertThrows(ConfigException.class, build);
            assertTrue(e.getMessage().contains("host name is not supported by java.net.http"), e.getMessage());
        }
    }

    @Test
    void retryConfigNormalizes() {
        RetryConfig r = new RetryConfig(-1, null, Duration.ZERO);
        assertEquals(0, r.maxRetries());
        assertEquals(Duration.ofMillis(100), r.initialBackoff());
        assertEquals(Duration.ofSeconds(2), r.maxBackoff());
        assertEquals(2, RetryConfig.defaults().maxRetries());
        assertEquals(0, RetryConfig.none().maxRetries());
    }

    @Test
    void wireEnumsKeepUnknownValues() {
        assertEquals(OrderStatus.PAID, OrderStatus.of("ORDER_STATUS_PAID"));
        assertTrue(OrderStatus.of("ORDER_STATUS_PAID").isKnown());
        OrderStatus future = OrderStatus.of("ORDER_STATUS_REFUNDED_LATER");
        assertFalse(future.isKnown());
        assertEquals("ORDER_STATUS_REFUNDED_LATER", future.value());
        assertEquals(future, OrderStatus.of("ORDER_STATUS_REFUNDED_LATER"));
        assertNotEquals(future, OrderStatus.PAID);
        assertEquals(6, OrderStatus.values().size());
    }

    @Test
    void exceptionMessagesHaveNoSecrets() {
        ApiException e = new ApiException(401, "INVALID_TOKEN", "invalid", null, null,
            "x".getBytes(StandardCharsets.UTF_8));
        assertEquals("API error INVALID_TOKEN (401): invalid", e.getMessage());
        assertTrue(e.getDetails().isEmpty());
        assertTrue(e instanceof LinkException);
    }
}
