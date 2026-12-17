package me.linkmessenger.console;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import me.linkmessenger.console.FakeServer.Response;
import me.linkmessenger.console.otp.OtpLocale;
import me.linkmessenger.console.otp.SendOtpRequest;
import me.linkmessenger.console.otp.SendOtpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class OtpTest {
    private static final String PATH = "/sdk/v1/otp/send";
    private final FakeServer server = new FakeServer().token("test-token");
    private final TestKeys keys = TestKeys.generate();

    @AfterEach
    void close() {
        server.close();
    }

    private LinkClient client() {
        return TestSupport.builder(keys, server.url()).build();
    }

    @Test
    void normalizesPhoneAndSendsBearer() {
        server.on(PATH, r -> Response.json(200, "{\"request_id\":\"req_123\",\"phone\":\"+85251234567\","
            + "\"status\":\"queued\"}"));
        SendOtpResponse resp = client().otp().send(SendOtpRequest.builder().phone("85251234567").code("123456").build(),
            "signup:user-123:attempt-1");
        FakeServer.Request r = server.requests(PATH).get(0);
        assertEquals("+85251234567", r.json().get("phone"));
        assertEquals("123456", r.json().get("code"));
        assertEquals("Bearer test-token", r.header("Authorization"));
        assertNull(r.header("X-Link-Signature"));
        assertEquals("signup:user-123:attempt-1", r.header("Idempotency-Key"));
        assertEquals("link-console-sdk-java/" + LinkClient.VERSION, r.header("User-Agent"));
        assertEquals("otp", server.requests("/oauth/v1/token").get(0).form().get("scope"));
        assertEquals("+85251234567", resp.phone());
        assertEquals("req_123", resp.requestId());
        assertEquals("queued", resp.status());
        assertNull(resp.templateUsed());
        assertNull(resp.localeUsed());
    }

    @Test
    void passesLocaleTemplateAndVariables() {
        server.on(PATH, r -> Response.json(200, "{\"request_id\":\"req_123\",\"phone\":\"+85251234567\","
            + "\"status\":\"queued\",\"template_used\":\"tpl_a1b2c3d4e5f6g7h8\",\"locale_used\":\"en\"}"));
        SendOtpResponse resp = client().otp().send(SendOtpRequest.builder()
            .phone("85251234567").code("123456").locale(OtpLocale.ENGLISH).templateId("tpl_a1b2c3d4e5f6g7h8")
            .variable("name", "Alex").build());
        Map<?, ?> body = server.requests(PATH).get(0).json();
        assertEquals("en", body.get("locale"));
        assertEquals("tpl_a1b2c3d4e5f6g7h8", body.get("template_id"));
        assertEquals(Map.of("name", "Alex"), body.get("variables"));
        assertEquals("tpl_a1b2c3d4e5f6g7h8", resp.templateUsed());
        assertEquals("en", resp.localeUsed());
    }

    @Test
    void omitsEmptyOptionalFieldsAndGeneratesKey() {
        server.on(PATH, r -> Response.json(200, "{\"request_id\":\"req_123\",\"status\":\"queued\"}"));
        SendOtpResponse resp = client().otp().send(SendOtpRequest.builder().phone(" +85298765432 ").code(" 1234 ")
            .locale("  ").templateId("").build());
        FakeServer.Request r = server.requests(PATH).get(0);
        assertFalse(r.text().contains("\"locale\""), r.text());
        assertFalse(r.text().contains("template_id"));
        assertFalse(r.text().contains("variables"));
        assertEquals("1234", r.json().get("code"));
        assertTrue(r.header("Idempotency-Key").matches("^[0-9a-f-]{36}$"));
        assertEquals("+85298765432", resp.phone(), "empty response phone is filled with the normalized one");
    }

    @Test
    void rejectsInvalidInputBeforeIo() {
        LinkClient c = client();
        for (String phone : new String[] {"bad phone", "", "+0123456789", "1234567", "+1234567890123456", null}) {
            ValidationException e = assertThrows(ValidationException.class,
                () -> c.otp().send(SendOtpRequest.builder().phone(phone).code("123456").build()));
            assertEquals("phone must contain 8-15 digits and may start with +", e.getMessage());
        }
        for (String code : new String[] {"123", "12345678901", "12 34", "12-34", null}) {
            assertThrows(ValidationException.class,
                () -> c.otp().send(SendOtpRequest.builder().phone("+85251234567").code(code).build()));
        }
        assertThrows(ValidationException.class,
            () -> c.otp().send(SendOtpRequest.builder().phone("+85251234567").code("1234").build(), "bad key"));
        assertThrows(ValidationException.class, () -> c.otp().send(null));
        assertTrue(server.requests().isEmpty());
    }

    @Test
    void userAgentSuffix() {
        server.on(PATH, r -> Response.json(200, "{}"));
        LinkClient c = TestSupport.builder(keys, server.url()).userAgentSuffix("my-shop/2.1").build();
        c.otp().send(SendOtpRequest.builder().phone("+85251234567").code("1234").build());
        assertEquals("link-console-sdk-java/" + LinkClient.VERSION + " my-shop/2.1",
            server.requests(PATH).get(0).header("User-Agent"));
        assertEquals("link-console-sdk-java/" + LinkClient.VERSION + " my-shop/2.1",
            server.requests("/oauth/v1/token").get(0).header("User-Agent"));
    }
}
