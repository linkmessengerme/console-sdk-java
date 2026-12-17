package me.linkmessenger.console;

/**
 * The API answered with a body the SDK cannot accept: malformed JSON, wrong field types, a UserInfo subject
 * mismatch, or a payment or receipt answer that violates the contract.
 */
public class InvalidResponseException extends LinkException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message the description, never containing response data
     */
    public InvalidResponseException(String message) {
        super(message);
    }
}
