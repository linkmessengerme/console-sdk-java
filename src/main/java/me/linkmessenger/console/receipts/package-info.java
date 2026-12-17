/**
 * Online receipts: {@code client.receipts()} (scope {@code receipts}).
 *
 * <p>Money is in minor units ({@code long}, decimal strings on the wire). Domain refusals are thrown as
 * {@link me.linkmessenger.console.receipts.ReceiptResultException} subclasses and are never retried. The currency
 * and locale of a new receipt are required. Responses never contain the recipient phone.
 */
package me.linkmessenger.console.receipts;
