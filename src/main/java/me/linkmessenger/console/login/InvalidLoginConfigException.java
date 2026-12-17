package me.linkmessenger.console.login;

import me.linkmessenger.console.ConfigException;

/** The trusted Login configuration (issuer, API origin or client ids) is invalid. */
public class InvalidLoginConfigException extends ConfigException {
    private static final long serialVersionUID = 1L;

    /** Creates the exception. */
    public InvalidLoginConfigException() {
        super("invalid Login configuration");
    }
}
