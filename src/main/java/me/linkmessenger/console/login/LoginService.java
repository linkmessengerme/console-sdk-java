package me.linkmessenger.console.login;

import java.util.Map;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.ValidationException;
import me.linkmessenger.console.internal.UserInfoTransport;
import me.linkmessenger.console.internal.Wire;

/**
 * Login UserInfo ({@code GET /oauth/v1/userinfo}). Obtain it from {@code LinkClient.login()} or use
 * {@link LoginClient#getUserInfo(String, String)}.
 *
 * <p>Uses only the caller-supplied user access token: no app token, no retries, no redirects, no cookies and no
 * caching.
 */
public final class LoginService {
    private static final Wire WIRE = new Wire("invalid API response");

    private final UserInfoTransport transport;

    /**
     * Internal: use {@code LinkClient.login()}.
     *
     * @param transport the UserInfo transport
     */
    public LoginService(UserInfoTransport transport) {
        this.transport = transport;
    }

    /**
     * Reads fresh user data with a Login user access token.
     *
     * @param accessToken the user access token
     * @return the user data
     * @throws ValidationException when the token is malformed (before any I/O)
     * @throws InvalidResponseException when the answer is malformed
     * @throws ApiException for non-200 answers
     */
    public LoginUserInfo getUserInfo(String accessToken) {
        return getUserInfo(accessToken, null);
    }

    /**
     * Reads fresh user data and requires its subject to equal the one of your verified session.
     *
     * @param accessToken the user access token
     * @param expectedSubject the {@code sub} of your verified session, or {@code null}
     * @return the user data
     * @throws ValidationException when the token or expected subject is malformed (before any I/O)
     * @throws InvalidResponseException when the answer is malformed or its subject differs
     * @throws ApiException for non-200 answers
     */
    public LoginUserInfo getUserInfo(String accessToken, String expectedSubject) {
        UserInfoTransport.checkExpectedSubject(expectedSubject);
        Map<?, ?> m = transport.get("/oauth/v1/userinfo", accessToken);
        String sub = WIRE.string(m, "sub");
        String phone = WIRE.optString(m, "phone_number");
        LoginUserInfo info = new LoginUserInfo(sub, WIRE.optString(m, "name"), WIRE.optString(m, "preferred_username"),
            WIRE.optString(m, "picture"), phone, WIRE.optBool(m, "phone_number_verified"));
        UserInfoTransport.checkIdentity(sub, phone, expectedSubject);
        return phone == null
            ? new LoginUserInfo(sub, info.name(), info.preferredUsername(), info.picture(), null, null) : info;
    }
}
