package me.linkmessenger.console;

/**
 * The request did not produce an HTTP response: network failure, timeout or thread interruption. If the
 * calling thread was interrupted, its interrupt flag is kept set.
 */
public class ConnectionException extends LinkException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message the description
     */
    public ConnectionException(String message) {
        super(message);
    }

    /**
     * Creates the exception with a cause.
     *
     * @param message the description
     * @param cause the underlying cause, may be {@code null}
     */
    public ConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
