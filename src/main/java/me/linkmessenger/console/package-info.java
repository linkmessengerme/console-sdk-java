/**
 * Official server-side Java SDK for Link Console APIs.
 *
 * <p>Start with {@link me.linkmessenger.console.LinkClient}: it loads the OAuth client key-file, mints and caches
 * app access tokens per scope and exposes the product services {@code otp()}, {@code login()}, {@code miniApps()},
 * {@code payments()} and {@code receipts()}. Every exception thrown by the SDK is an unchecked
 * {@link me.linkmessenger.console.LinkException}.
 */
package me.linkmessenger.console;
