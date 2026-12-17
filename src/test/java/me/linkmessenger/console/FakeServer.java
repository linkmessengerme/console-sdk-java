package me.linkmessenger.console;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import me.linkmessenger.console.internal.Json;

/** A real HTTP server on 127.0.0.1 and a random port, with per-path handlers and a request log. */
public final class FakeServer implements AutoCloseable {
    private final HttpServer server;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Map<String, Handler> handlers = new ConcurrentHashMap<>();
    private final List<Request> requests = Collections.synchronizedList(new ArrayList<>());

    /** Handles one request. */
    @FunctionalInterface
    public interface Handler {
        /**
         * Answers a request.
         *
         * @param request the request
         * @return the response
         * @throws Exception on failure (answered with 500)
         */
        Response handle(Request request) throws Exception;
    }

    /**
     * A received request.
     *
     * @param method the method
     * @param path the path
     * @param headers headers with lower-case names
     * @param body the body
     */
    public record Request(String method, String path, Map<String, List<String>> headers, byte[] body) {
        /**
         * Returns a header.
         *
         * @param name the name, any case
         * @return the first value, or {@code null}
         */
        public String header(String name) {
            List<String> values = headers.get(name.toLowerCase(Locale.ROOT));
            return values == null || values.isEmpty() ? null : values.get(0);
        }

        /**
         * Returns the body as UTF-8.
         *
         * @return the text
         */
        public String text() {
            return new String(body, StandardCharsets.UTF_8);
        }

        /**
         * Parses the body as a JSON object.
         *
         * @return the object
         */
        public Map<?, ?> json() {
            try {
                return (Map<?, ?>) Json.parse(body);
            } catch (Exception e) {
                throw new AssertionError("request body is not JSON: " + text(), e);
            }
        }

        /**
         * Parses the body as a form.
         *
         * @return the fields
         */
        public Map<String, String> form() {
            Map<String, String> out = new LinkedHashMap<>();
            for (String pair : text().split("&")) {
                int eq = pair.indexOf('=');
                out.put(URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8),
                    URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
            }
            return out;
        }
    }

    /**
     * A response.
     *
     * @param status the status
     * @param headers the headers
     * @param body the body
     */
    public record Response(int status, Map<String, String> headers, byte[] body) {
        /**
         * A JSON response.
         *
         * @param status the status
         * @param json the body
         * @return the response
         */
        public static Response json(int status, String json) {
            return of(status, "application/json", json.getBytes(StandardCharsets.UTF_8));
        }

        /**
         * A response with a content type.
         *
         * @param status the status
         * @param contentType the content type
         * @param body the body
         * @return the response
         */
        public static Response of(int status, String contentType, byte[] body) {
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Content-Type", contentType);
            return new Response(status, headers, body);
        }

        /**
         * Adds a header.
         *
         * @param name the name
         * @param value the value
         * @return a new response
         */
        public Response header(String name, String value) {
            Map<String, String> copy = new LinkedHashMap<>(headers);
            copy.put(name, value);
            return new Response(status, copy, body);
        }
    }

    /** Starts the server. */
    public FakeServer() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(executor);
        server.createContext("/", this::dispatch);
        server.start();
    }

    /**
     * Returns the base URL.
     *
     * @return {@code http://127.0.0.1:<port>}
     */
    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /**
     * Registers a handler.
     *
     * @param path the exact path
     * @param handler the handler
     * @return this server
     */
    public FakeServer on(String path, Handler handler) {
        handlers.put(path, handler);
        return this;
    }

    /**
     * Serves {@code /oauth/v1/token} with a fixed token.
     *
     * @param token the access token
     * @return this server
     */
    public FakeServer token(String token) {
        return on("/oauth/v1/token",
            r -> Response.json(200,
                "{\"access_token\":\"" + token + "\",\"token_type\":\"Bearer\",\"expires_in\":900}"));
    }

    /**
     * Returns the requests received for a path.
     *
     * @param path the path
     * @return the requests in arrival order
     */
    public List<Request> requests(String path) {
        List<Request> out = new ArrayList<>();
        synchronized (requests) {
            for (Request r : requests) {
                if (r.path().equals(path)) {
                    out.add(r);
                }
            }
        }
        return out;
    }

    /**
     * Returns all requests.
     *
     * @return the requests in arrival order
     */
    public List<Request> requests() {
        synchronized (requests) {
            return new ArrayList<>(requests);
        }
    }

    private void dispatch(HttpExchange exchange) throws IOException {
        try (exchange) {
            byte[] body;
            try (InputStream in = exchange.getRequestBody()) {
                body = in.readAllBytes();
            }
            Map<String, List<String>> headers = new LinkedHashMap<>();
            exchange.getRequestHeaders().forEach((k, v) -> headers.put(k.toLowerCase(Locale.ROOT), List.copyOf(v)));
            Request request = new Request(exchange.getRequestMethod(), exchange.getRequestURI().getPath(), headers,
                body);
            requests.add(request);
            Handler handler = handlers.get(request.path());
            Response response;
            try {
                response = handler == null ? Response.json(404, "{\"error\":{\"code\":\"NOT_FOUND\"}}")
                    : handler.handle(request);
            } catch (Exception e) {
                response = Response.json(500, "{}");
            }
            response.headers().forEach((k, v) -> exchange.getResponseHeaders().set(k, v));
            exchange.sendResponseHeaders(response.status(), response.body().length == 0 ? -1 : response.body().length);
            if (response.body().length > 0) {
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(response.body());
                }
            }
        }
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
