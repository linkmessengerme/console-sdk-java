package me.linkmessenger.console.login;

import java.time.Instant;

/**
 * Verified identity from a Login ID token. It is not permission to read phone data; use UserInfo for that.
 *
 * @param issuer the configured issuer
 * @param subject the user subject; map {@code (issuer, subject)} to your account
 * @param clientId the Login client id the token was issued to
 * @param nonce the nonce, equal to the expected one
 * @param issuedAt the {@code iat} time
 * @param expiresAt the {@code exp} time
 * @param deviceTrust Link's view of the signing-in device, one of the {@link DeviceTrust} constants or a newer
 *     value passed through unchanged; {@code null} when device attestation is off or the claim is malformed
 */
public record IdTokenClaims(String issuer, String subject, String clientId, String nonce, Instant issuedAt,
        Instant expiresAt, String deviceTrust) {
}
