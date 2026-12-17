package me.linkmessenger.console;

/** Invalid request input (phone, code, user token, payment or receipt request). Thrown before any I/O. */
public class ValidationException extends LinkException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message the description, never containing the rejected value
     */
    public ValidationException(String message) {
        super(message);
    }
}
