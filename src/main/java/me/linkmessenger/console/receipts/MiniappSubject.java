package me.linkmessenger.console.receipts;

/**
 * A receipt recipient addressed by Mini App id and the verified subject.
 *
 * @param appId the Mini App id
 * @param sub the verified user subject
 */
public record MiniappSubject(String appId, String sub) {
}
