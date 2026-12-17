package me.linkmessenger.console.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import me.linkmessenger.console.LinkClient;
import org.junit.jupiter.api.Test;

class IdempotencyTest {
    private static final String UUID_V4 = "^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$";

    @Test
    void generatedKeyIsValidForGateway() {
        String key = LinkClient.newIdempotencyKey();
        assertTrue(Idempotency.isValid(key));
        assertTrue(key.matches(UUID_V4), key);
        assertNotEquals(key, Idempotency.newKey());
    }

    @Test
    void validateRejectsSpacesAndLongKeys() {
        assertFalse(Idempotency.isValid("bad key"));
        assertFalse(Idempotency.isValid(""));
        assertFalse(Idempotency.isValid("a".repeat(256)));
        assertTrue(Idempotency.isValid("a".repeat(255)));
        assertTrue(Idempotency.isValid(" signup:user-123:attempt_1 "));
    }

    @Test
    void resolveGeneratesTrimsAndLimits() {
        assertTrue(Idempotency.resolve(null, 128).matches(UUID_V4));
        assertTrue(Idempotency.resolve("   ", 128).matches(UUID_V4));
        assertEquals("order-1:v1", Idempotency.resolve(" order-1:v1 ", 128));
        assertNull(Idempotency.resolve("a".repeat(129), 128));
        assertEquals("a".repeat(128), Idempotency.resolve("a".repeat(128), 128));
        assertNull(Idempotency.resolve("bad key", 255));
    }
}
