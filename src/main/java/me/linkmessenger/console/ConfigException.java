package me.linkmessenger.console;

/** Invalid credentials (key-file, private key, URLs) or client options. Thrown before any request is sent. */
public class ConfigException extends LinkException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message the description, never containing key material
     */
    public ConfigException(String message) {
        super(message);
    }

    /**
     * Creates the exception with a cause.
     *
     * @param message the description, never containing key material
     * @param cause the underlying cause, may be {@code null}
     */
    public ConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
