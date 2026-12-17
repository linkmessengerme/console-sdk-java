package me.linkmessenger.console;

/**
 * Base class of every exception thrown by the SDK. All SDK exceptions are unchecked.
 *
 * <p>Messages never contain access tokens, private keys, phone numbers or raw user data.
 */
public abstract class LinkException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with a message.
     *
     * @param message the description, without secrets or user data
     */
    protected LinkException(String message) {
        super(message);
    }

    /**
     * Creates an exception with a message and a cause.
     *
     * @param message the description, without secrets or user data
     * @param cause the underlying cause, may be {@code null}
     */
    protected LinkException(String message, Throwable cause) {
        super(message, cause);
    }
}
