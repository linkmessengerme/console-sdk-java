package me.linkmessenger.console.login;

import me.linkmessenger.console.LinkException;

/** The ID token was rejected: malformed, wrong issuer, audience, nonce or time, unknown key or bad signature. */
public class InvalidIdTokenException extends LinkException {
    private static final long serialVersionUID = 1L;

    /** Creates the exception. */
    public InvalidIdTokenException() {
        super("ID token validation failed");
    }
}
