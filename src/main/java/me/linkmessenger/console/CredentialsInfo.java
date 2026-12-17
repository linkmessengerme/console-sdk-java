package me.linkmessenger.console;

/**
 * Non-secret facts about the credentials of a client. The private key is never exposed.
 *
 * @param type the key-file type, {@code link_oauth_client}
 * @param clientId the OAuth client id
 * @param projectId the Console project id, empty when the key-file has none
 * @param environment {@code live} or {@code test}, empty when the key-file has none
 * @param apiBaseUrl the API base URL requests are sent to
 */
public record CredentialsInfo(String type, String clientId, String projectId, String environment,
        String apiBaseUrl) {
}
