package me.linkmessenger.console.miniapps;

import java.util.Map;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.InvalidResponseException;
import me.linkmessenger.console.ValidationException;
import me.linkmessenger.console.internal.UserInfoTransport;
import me.linkmessenger.console.internal.Wire;

/**
 * Mini Apps UserInfo ({@code GET /miniapps/v1/userinfo}). Obtain it from {@code LinkClient.miniApps()}.
 *
 * <p>Uses only the caller-supplied {@code ma_} token: no app token, no retries, no redirects, no cookies and no
 * caching.
 */
public final class MiniAppsService {
    private static final Wire WIRE = new Wire("invalid API response");

    private final UserInfoTransport transport;

    /**
     * Internal: use {@code LinkClient.miniApps()}.
     *
     * @param transport the UserInfo transport
     */
    public MiniAppsService(UserInfoTransport transport) {
        this.transport = transport;
    }

    /**
     * Reads fresh user data with the {@code ma_} token returned by Mini App init.
     *
     * @param accessToken the {@code ma_} token
     * @return the user data
     * @throws ValidationException when the token is malformed (before any I/O)
     * @throws InvalidResponseException when the answer is malformed
     * @throws ApiException for non-200 answers
     */
    public MiniAppUserInfo getUserInfo(String accessToken) {
        return getUserInfo(accessToken, null);
    }

    /**
     * Reads fresh user data and requires its subject to equal the one of your verified session.
     *
     * @param accessToken the {@code ma_} token
     * @param expectedSubject the {@code sub} of your verified Mini App session, or {@code null}
     * @return the user data
     * @throws ValidationException when the token or expected subject is malformed (before any I/O)
     * @throws InvalidResponseException when the answer is malformed or its subject differs
     * @throws ApiException for non-200 answers
     */
    public MiniAppUserInfo getUserInfo(String accessToken, String expectedSubject) {
        if (!UserInfoTransport.isMiniAppToken(accessToken)) {
            throw new ValidationException("a valid user access token is required");
        }
        UserInfoTransport.checkExpectedSubject(expectedSubject);
        Map<?, ?> m = transport.get("/miniapps/v1/userinfo", accessToken);
        String sub = WIRE.string(m, "sub");
        Map<?, ?> p = WIRE.optObject(m, "profile");
        MiniAppProfile profile = p == null ? null
            : new MiniAppProfile(WIRE.optString(p, "name"), WIRE.optString(p, "username"),
                WIRE.optString(p, "avatar_url"));
        String phone = WIRE.optString(m, "phone_number");
        Boolean verified = WIRE.optBool(m, "phone_number_verified");
        UserInfoTransport.checkIdentity(sub, phone, expectedSubject);
        return new MiniAppUserInfo(sub, profile, phone, phone == null ? null : verified);
    }
}
