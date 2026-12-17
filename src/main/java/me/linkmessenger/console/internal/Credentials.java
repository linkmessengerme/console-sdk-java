package me.linkmessenger.console.internal;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.util.Map;
import java.util.regex.Pattern;
import me.linkmessenger.console.ConfigException;

/** A validated {@code link_oauth_client} key-file with its private key parsed. */
public final class Credentials {
    /** The only supported key-file type. */
    public static final String TYPE_OAUTH_CLIENT = "link_oauth_client";
    private static final Pattern EMPTY_AUTHORITY = Pattern.compile("^[A-Za-z][A-Za-z0-9+.-]*://([/?#].*)?$");

    private final String type;
    private final String clientId;
    private final PrivateKey privateKey;
    private final String tokenUrl;
    private final String apiBaseUrl;
    private final String issuer;
    private final String environment;
    private final String projectId;

    private Credentials(String type, String clientId, PrivateKey privateKey, String tokenUrl, String apiBaseUrl,
            String issuer, String environment, String projectId) {
        this.type = type;
        this.clientId = clientId;
        this.privateKey = privateKey;
        this.tokenUrl = tokenUrl;
        this.apiBaseUrl = apiBaseUrl;
        this.issuer = issuer;
        this.environment = environment;
        this.projectId = projectId;
    }

    /**
     * Loads a key-file.
     *
     * @param path the file
     * @return the credentials
     * @throws ConfigException when the file cannot be read or is invalid
     */
    public static Credentials loadFile(Path path) {
        if (path == null || path.toString().isBlank()) {
            throw new ConfigException("credentials file path is required");
        }
        byte[] data;
        try {
            data = Files.readAllBytes(path);
        } catch (IOException e) {
            throw new ConfigException("read credentials file: " + e.getClass().getSimpleName());
        }
        return loadJson(data);
    }

    /**
     * Loads key-file JSON.
     *
     * @param json the UTF-8 JSON bytes
     * @return the credentials
     * @throws ConfigException when the JSON is invalid
     */
    public static Credentials loadJson(byte[] json) {
        Object tree;
        try {
            tree = Json.parse(json);
        } catch (JsonException e) {
            throw new ConfigException("decode credentials JSON: " + e.getMessage());
        }
        if (!(tree instanceof Map)) {
            throw new ConfigException("decode credentials JSON: expected an object");
        }
        Map<?, ?> m = (Map<?, ?>) tree;
        String type = field(m, "type");
        String clientId = field(m, "client_id");
        String privateKeyPem = field(m, "private_key");
        String tokenUrl = field(m, "token_url");
        String apiBaseUrl = field(m, "api_base_url");
        String issuer = field(m, "issuer");
        String environment = field(m, "environment");
        String projectId = field(m, "project_id");
        if (!TYPE_OAUTH_CLIENT.equals(type)) {
            throw new ConfigException("credentials type must be \"" + TYPE_OAUTH_CLIENT + "\"");
        }
        if (clientId.isEmpty()) {
            throw new ConfigException("credentials client_id is required");
        }
        PrivateKey key = parseKey(privateKeyPem);
        return normalize(type, clientId, key, tokenUrl, apiBaseUrl, issuer, environment, projectId);
    }

    /**
     * Builds credentials from a client id, PEM private key and API base URL; the token URL and issuer are derived.
     *
     * @param clientId the client id
     * @param privateKeyPem the PEM PKCS#8 Ed25519 key
     * @param apiBaseUrl the API base URL
     * @return the credentials
     * @throws ConfigException when a value is invalid
     */
    public static Credentials fromClientKey(String clientId, String privateKeyPem, String apiBaseUrl) {
        PrivateKey key = parseKey(privateKeyPem);
        String id = clientId == null ? "" : clientId.trim();
        if (id.isEmpty()) {
            throw new ConfigException("credentials client_id is required");
        }
        return normalize(TYPE_OAUTH_CLIENT, id, key, "", apiBaseUrl == null ? "" : apiBaseUrl.trim(), "", "", "");
    }

    /**
     * Returns a copy whose requests go to another base URL: {@code api_base_url} is replaced and the token URL
     * becomes {@code base + "/oauth/v1/token"}; the issuer is kept.
     *
     * @param baseUrl the normalized base URL (trimmed, without trailing slash)
     * @return the copy
     */
    public Credentials withBaseUrl(String baseUrl) {
        validateUrl(baseUrl, "api_base_url");
        String token = trimRightSlash(baseUrl) + "/oauth/v1/token";
        return new Credentials(type, clientId, privateKey, token, baseUrl, issuer, environment, projectId);
    }

    private static PrivateKey parseKey(String pem) {
        try {
            return Ed25519.parsePrivateKeyPem(pem);
        } catch (IllegalArgumentException e) {
            throw new ConfigException(e.getMessage());
        }
    }

    private static Credentials normalize(String type, String clientId, PrivateKey key, String tokenUrl,
            String apiBaseUrl, String issuer, String environment, String projectId) {
        validateUrl(apiBaseUrl, "api_base_url");
        String base = trimRightSlash(apiBaseUrl);
        String token = tokenUrl.isEmpty() ? base + "/oauth/v1/token" : tokenUrl;
        String iss = issuer.isEmpty() ? base : issuer;
        validateUrl(token, "token_url");
        return new Credentials(type, clientId, key, token, apiBaseUrl, iss, environment, projectId);
    }

    private static String field(Map<?, ?> m, String name) {
        Object value = m.get(name);
        if (value == null) {
            return "";
        }
        if (!(value instanceof String)) {
            throw new ConfigException("decode credentials JSON: " + name + " must be a string");
        }
        return ((String) value).trim();
    }

    /**
     * Removes trailing slashes.
     *
     * @param s the text
     * @return the text without trailing {@code /}
     */
    public static String trimRightSlash(String s) {
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '/') {
            end--;
        }
        return s.substring(0, end);
    }

    /**
     * Validates a credentials URL like Go {@code url.Parse}: http or https scheme, a non-empty host, a numeric port
     * when one is given, no fragment. User info is allowed. The host is read from the raw authority, so a missing
     * host and a host name that {@code java.net.http} cannot connect to (for example one with {@code _}) get
     * different messages; the latter is rejected here because every request to it would fail.
     *
     * @param raw the URL
     * @param field the key-file field name used in the message
     * @return the parsed URL
     * @throws ConfigException when invalid
     */
    public static URI validateUrl(String raw, String field) {
        String prefix = "credentials " + field;
        String text = raw == null ? "" : raw.trim();
        URI uri;
        try {
            uri = new URI(text);
        } catch (URISyntaxException e) {
            // java.net.URI rejects an empty authority ("https://"), which Go parses as a URL without a host.
            if (!EMPTY_AUTHORITY.matcher(text).matches()) {
                throw new ConfigException(prefix + " is invalid");
            }
            checkScheme(text.substring(0, text.indexOf(':')), prefix);
            throw new ConfigException(prefix + " host is required");
        }
        checkScheme(uri.getScheme(), prefix);
        String authority = uri.getRawAuthority();
        if (authority == null) {
            throw new ConfigException(prefix + " host is required");
        }
        String hostPort = authority.substring(authority.lastIndexOf('@') + 1);
        String host = hostPort;
        String port = "";
        if (hostPort.startsWith("[")) {
            int close = hostPort.indexOf(']');
            if (close < 0) {
                throw new ConfigException(prefix + " is invalid");
            }
            host = hostPort.substring(0, close + 1);
            port = hostPort.substring(close + 1);
        } else if (hostPort.indexOf(':') >= 0) {
            host = hostPort.substring(0, hostPort.indexOf(':'));
            port = hostPort.substring(hostPort.indexOf(':'));
        }
        if (host.isEmpty()) {
            throw new ConfigException(prefix + " host is required");
        }
        if (!port.isEmpty() && !port.matches(":[0-9]*")) {
            throw new ConfigException(prefix + " is invalid");
        }
        if (uri.getRawFragment() != null) {
            throw new ConfigException(prefix + " must not include a fragment");
        }
        if (uri.getHost() == null || uri.getHost().isEmpty()) {
            throw new ConfigException(prefix + " host name is not supported by java.net.http, which accepts only "
                + "letters, digits, '-' and '.' in host names (no '_'); use a DNS alias without '_' or an IP address");
        }
        return uri;
    }

    private static void checkScheme(String scheme, String prefix) {
        if (scheme == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
            throw new ConfigException(prefix + " must use http or https");
        }
    }

    /**
     * Returns the key-file type.
     *
     * @return the type
     */
    public String type() {
        return type;
    }

    /**
     * Returns the client id.
     *
     * @return the client id
     */
    public String clientId() {
        return clientId;
    }

    /**
     * Returns the private key.
     *
     * @return the private key
     */
    public PrivateKey privateKey() {
        return privateKey;
    }

    /**
     * Returns the token URL.
     *
     * @return the token URL
     */
    public String tokenUrl() {
        return tokenUrl;
    }

    /**
     * Returns the API base URL.
     *
     * @return the API base URL
     */
    public String apiBaseUrl() {
        return apiBaseUrl;
    }

    /**
     * Returns the issuer used as the client assertion audience.
     *
     * @return the issuer
     */
    public String issuer() {
        return issuer;
    }

    /**
     * Returns the environment.
     *
     * @return {@code live}, {@code test} or empty
     */
    public String environment() {
        return environment;
    }

    /**
     * Returns the project id.
     *
     * @return the project id or empty
     */
    public String projectId() {
        return projectId;
    }

    @Override
    public String toString() {
        return "Credentials{clientId=" + clientId + ", apiBaseUrl=" + apiBaseUrl + "}";
    }
}
