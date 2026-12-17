package me.linkmessenger.console.internal;

import java.net.URI;
import java.net.URISyntaxException;

/** Checks for trusted API origins used with user tokens and Login key sources. */
public final class Origins {
    private Origins() {
    }

    /**
     * Whether a host is a loopback name or address.
     *
     * @param host the host as returned by {@link URI#getHost()}
     * @return whether HTTP is allowed for it
     */
    public static boolean isLoopback(String host) {
        return "localhost".equals(host) || "127.0.0.1".equals(host) || "::1".equals(host) || "[::1]".equals(host);
    }

    /**
     * Whether a base URL can receive a user bearer: https (http only on loopback), a host, no user info, query or
     * fragment, and an empty or {@code /} path.
     *
     * @param base the base URL
     * @return whether it is trusted
     */
    public static boolean isTrustedUserInfoBase(String base) {
        URI u;
        try {
            u = new URI(base);
        } catch (URISyntaxException e) {
            return false;
        }
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(java.util.Locale.ROOT);
        String host = u.getHost();
        if (host == null || host.isEmpty() || u.isOpaque()) {
            return false;
        }
        boolean local = isLoopback(host);
        if (!(scheme.equals("https") || (scheme.equals("http") && local))) {
            return false;
        }
        String path = u.getRawPath() == null ? "" : u.getRawPath();
        return u.getRawUserInfo() == null && u.getRawQuery() == null && u.getRawFragment() == null
            && (path.isEmpty() || path.equals("/"));
    }

    /**
     * Normalizes a Login origin: like {@link #isTrustedUserInfoBase} and without whitespace, backslashes,
     * {@code ?} or {@code #}; a trailing {@code /} is removed.
     *
     * @param raw the configured origin
     * @return the origin without trailing slash, or {@code null} when not acceptable
     */
    public static String loginOrigin(String raw) {
        if (raw == null || raw.isEmpty() || raw.matches("(?s).*[\\\\ \\t\\r\\n?#].*")) {
            return null;
        }
        if (!isTrustedUserInfoBase(raw)) {
            return null;
        }
        return raw.endsWith("/") ? raw.substring(0, raw.length() - 1) : raw;
    }
}
