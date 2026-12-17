import java.nio.file.Path;
import me.linkmessenger.console.ClientOptions;
import me.linkmessenger.console.LinkClient;

/** Shared helpers for the examples. */
final class Examples {
    private Examples() {
    }

    /**
     * Returns a required environment variable or exits.
     *
     * @param name the variable name
     * @return its value
     */
    static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isEmpty()) {
            System.err.println("set " + name + " before running");
            System.exit(2);
        }
        return value;
    }

    /**
     * Creates a client from the key file in {@code LINK_KEY_FILE}; the optional {@code LINK_API_BASE_URL} overrides
     * the API URL, for example for a local mock server.
     *
     * @return the client
     */
    static LinkClient client() {
        ClientOptions options = ClientOptions.builder().baseUrl(System.getenv("LINK_API_BASE_URL")).build();
        return LinkClient.fromFile(Path.of(required("LINK_KEY_FILE")), options);
    }
}
