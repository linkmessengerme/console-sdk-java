# Changelog

## 0.5.0 — Unreleased

First release of the Java SDK. Feature parity with the Go, Node and Python SDKs at
0.4.0, plus online receipts and the Login `device_trust` claim.

The first version is 0.5.0 so that it matches the Go, Node and Python SDKs release that adds receipts.

- Receipts never use a random idempotency key: `create` needs a key or `externalId` (key `ext-` + 40 hex of
  SHA-256), mark-paid/cancel default to `paid-<id>` / `cancel-<id>`; unknown receipt kinds are kept, not rejected.
- `LinkClient` from a Console key file (`fromFile`, `fromJson`) or `builder(clientId, pem, baseUrl)`;
  thread-safe, zero runtime dependencies (JDK `HttpClient`, JDK Ed25519, internal JSON), Java 17+.
- OAuth2 `client_credentials` with an Ed25519 `private_key_jwt` assertion; a separate lazily minted
  token cache per scope (`otp`, `payments`, `receipts`), refreshed once on 401.
- OTP: `client.otp().send(...)` with phone normalization, locale, template and variables, and a
  generated or caller-supplied `Idempotency-Key`.
- Login and Mini Apps UserInfo with the caller's user bearer only: no retries, redirects or cookies,
  64 KiB limit, optional expected-subject binding.
- `LoginClient.verifyIdToken`: EdDSA signature and `kid`, issuer, single audience, `azp`, times
  with 30 s tolerance and the backend nonce; shared five-minute key cache with coalesced loads.
  `IdTokenClaims.deviceTrust()` reports the `device_trust` claim (`verified`, `unlocked`,
  `mismatch`, `none`, or another lowercase value), `null` when absent or malformed.
- Mini Apps merchant payments: create, get, lookup by merchant reference, cancel and record
  fulfillment, with typed requests, records and open enums; lossless int64; body-level operation ids.
- Online receipts: `client.receipts()` with `create`, `get`, `getByExternalId`, `markInvoicePaid`
  and `cancelInvoice`; refusals are typed `ReceiptResultException` subclasses.
- Receipts are in beta: they work once Link enables them for your project.
- `receipts().create` requires `currency` (ISO 4217, upper case, for example `USD`) and `locale`
  (BCP 47, for example `en-US`) and throws `ValidationException` without them, before any request.
- A business refusal (an answer with a `result` code and no error code) is final and is not retried,
  even with HTTP 429 or 503; gateway errors without a result code are still retried with the same key.
- Examples `receipts-create-sale`, `receipts-refund` and `receipts-invoice` (`ReceiptsCreateSale`,
  `ReceiptsRefund`, `ReceiptsInvoice`) replace the single `Receipts` example.
- Typed unchecked exceptions: `ApiException`, `AuthenticationException`, `RateLimitException`,
  `IdempotencyException`, `ConnectionException`, `ValidationException`, `ConfigException`,
  `InvalidResponseException`.
- Bounded exponential backoff with jitter for idempotent calls on transport errors and
  408/429/5xx; `RetryConfig` to tune or disable.
- Hardened against malformed input: `userAgentSuffix` must be printable ASCII (`ConfigException`
  when set); a token endpoint `access_token` that is not a valid header value is an
  `AuthenticationException` without the token; a request the JDK refuses to build is a
  `ConnectionException` that never echoes header values; `expires_in` is saturated (no overflow).
- URL validation reads the host from the raw authority, like Go `url.Parse`: a missing host,
  a non-numeric port and a host name `java.net.http` cannot reach (for example one with `_`)
  get distinct `ConfigException` messages at build time. See the README for the `_` limitation.
