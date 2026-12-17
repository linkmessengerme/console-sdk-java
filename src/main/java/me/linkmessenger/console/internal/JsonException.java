package me.linkmessenger.console.internal;

/** Malformed JSON. The message names a position, never the content. */
public final class JsonException extends Exception {
    private static final long serialVersionUID = 1L;

    JsonException(String message) {
        super(message);
    }
}
