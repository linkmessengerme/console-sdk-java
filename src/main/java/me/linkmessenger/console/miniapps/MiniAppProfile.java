package me.linkmessenger.console.miniapps;

/**
 * The public profile of a Mini App user. Each field is {@code null} when not authorized or not set.
 *
 * @param name the display name, or {@code null}
 * @param username the username, or {@code null}
 * @param avatarUrl the avatar URL, or {@code null}
 */
public record MiniAppProfile(String name, String username, String avatarUrl) {
}
