package me.linkmessenger.console.login;

import me.linkmessenger.console.LinkException;

/** The OpenID discovery document or the signing keys (JWKS) could not be loaded or were not trustworthy. */
public class LoginKeySourceException extends LinkException {
    private static final long serialVersionUID = 1L;

    /** Creates the exception. */
    public LoginKeySourceException() {
        super("Login signing keys unavailable");
    }
}
