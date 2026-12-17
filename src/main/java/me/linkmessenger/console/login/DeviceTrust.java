package me.linkmessenger.console.login;

/** Device trust levels reported in {@link IdTokenClaims#deviceTrust()}. */
public final class DeviceTrust {
    /** The genuine app on a genuine device. */
    public static final String VERIFIED = "verified";
    /** A hardware key on a device whose system cannot be trusted (unlocked bootloader). Android only. */
    public static final String UNLOCKED = "unlocked";
    /** A genuine attestation of a different app. */
    public static final String MISMATCH = "mismatch";
    /** Nothing is known about the device. */
    public static final String NONE = "none";

    private DeviceTrust() {
    }
}
