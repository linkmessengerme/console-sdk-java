package me.linkmessenger.console.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {
    @Test
    void parsesAllValueTypesLosslessly() throws Exception {
        Map<?, ?> m = (Map<?, ?>) Json.parse(" {\"s\":\"a\\u00e9\\n\\\"\",\"t\":true,\"f\":false,\"n\":null,"
            + "\"max\":9223372036854775807,\"min\":-9223372036854775808,\"big\":9223372036854775808,"
            + "\"d\":2.5,\"e\":1e3,\"z\":-0,\"a\":[1,[],{}]} ");
        assertEquals("a\u00e9\n\"", m.get("s"));
        assertEquals(Boolean.TRUE, m.get("t"));
        assertEquals(Boolean.FALSE, m.get("f"));
        assertTrue(m.containsKey("n"));
        assertNull(m.get("n"));
        assertEquals(Long.MAX_VALUE, m.get("max"));
        assertEquals(Long.MIN_VALUE, m.get("min"));
        assertEquals(new BigInteger("9223372036854775808"), m.get("big"));
        assertEquals(new BigDecimal("2.5"), m.get("d"));
        assertEquals(new BigDecimal("1e3"), m.get("e"));
        assertEquals(0L, m.get("z"));
        assertEquals(List.of(1L, List.of(), Map.of()), m.get("a"));
    }

    @Test
    void decodesSurrogatePairs() throws Exception {
        assertEquals("\uD83D\uDE00", Json.parse("\"\\ud83d\\ude00\""));
        assertEquals("\uD83D\uDE00", Json.parse("\"\uD83D\uDE00\"".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void rejectsMalformedInput() {
        String[] bad = {"", "{", "[1,]", "{\"a\":1,}", "01", "1.", ".5", "-", "1e", "+1", "tru", "nul", "\"\\x\"",
            "\"\u0001\"", "{\"a\" 1}", "{a:1}", "[1 2]", "1 2", "{\"a\":1,\"a\":2}", "\"\\u12G4\"", "'a'", "NaN",
            "\uFEFF{}"};
        for (String input : bad) {
            assertThrows(JsonException.class, () -> Json.parse(input), input);
        }
        assertThrows(JsonException.class, () -> Json.parse(new byte[] {'"', (byte) 0xff, '"'}));
        assertThrows(JsonException.class, () -> Json.parse(new byte[] {'"', (byte) 0xc0, (byte) 0xaf, '"'}));
        assertThrows(JsonException.class, () -> Json.parse("[".repeat(600) + "]".repeat(600)));
    }

    @Test
    void errorMessagesDoNotEchoContent() {
        JsonException e = assertThrows(JsonException.class, () -> Json.parse("{\"key\":SECRET}"));
        assertFalse(e.getMessage().contains("SECRET"));
    }

    @Test
    void writesCompactJson() throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("s", "q\"\\\n\t\u0001\u00e9");
        m.put("i", 9223372036854775807L);
        m.put("d", 2.0);
        m.put("h", 2.5);
        m.put("b", true);
        m.put("n", null);
        m.put("l", List.of(1, "x"));
        m.put("lone", "\uD800x");
        String json = Json.write(m);
        assertEquals("{\"s\":\"q\\\"\\\\\\n\\t\\u0001\u00e9\",\"i\":9223372036854775807,\"d\":2,\"h\":2.5,\"b\":true,"
            + "\"n\":null,\"l\":[1,\"x\"],\"lone\":\"\\ud800x\"}", json);
        assertEquals("q\"\\\n\t\u0001\u00e9", ((Map<?, ?>) Json.parse(json)).get("s"));
        assertThrows(IllegalArgumentException.class, () -> Json.write(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> Json.write(new Object()));
    }
}
