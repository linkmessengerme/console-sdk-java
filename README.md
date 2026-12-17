# Link Console Java SDK

Official Java SDK for Link Developer Platform server-side APIs: OTP delivery,
Login with Link, Mini Apps UserInfo, Mini Apps merchant payments and online receipts.

The SDK authenticates with OAuth2 `client_credentials` using an Ed25519
`private_key_jwt` client assertion, mints and caches short-lived access tokens per
scope, sends the gateway headers, handles idempotency keys and retries, and maps
API failures to typed unchecked exceptions.

- Java 17 or newer. Zero runtime dependencies: the JDK `HttpClient`, the JDK
  Ed25519 provider and an internal JSON codec.
- `LinkClient` is immutable and thread-safe; create one per key file and share it.
- Kotlin-friendly: unchecked exceptions, builders for requests, records for
  responses, nullable fields (never `Optional`) and `java.time` types.

Repository: https://github.com/linkmessengerme/console-sdk-java

## Install

Maven:

```xml
<dependency>
  <groupId>me.linkmessenger</groupId>
  <artifactId>link-console-sdk</artifactId>
  <version>0.5.0</version>
</dependency>
```

Gradle (Kotlin DSL):

```kotlin
implementation("me.linkmessenger:link-console-sdk:0.5.0")
```

## Quickstart

```java
import java.nio.file.Path;
import java.time.Duration;
import me.linkmessenger.console.ClientOptions;
import me.linkmessenger.console.LinkClient;
import me.linkmessenger.console.otp.OtpLocale;
import me.linkmessenger.console.otp.SendOtpRequest;
import me.linkmessenger.console.otp.SendOtpResponse;

LinkClient client = LinkClient.fromFile(Path.of("link-oauth-client.json"),
    ClientOptions.builder().timeout(Duration.ofSeconds(10)).build());

SendOtpResponse resp = client.otp().send(SendOtpRequest.builder()
    .phone("+85251234567")
    .code("123456")
    .locale(OtpLocale.ENGLISH) // optional; the gateway detects it from the phone when absent
    .build(), "signup:user-123:attempt-1");

System.out.println(resp.requestId() + " " + resp.status());
```

### Kotlin

```kotlin
val client = LinkClient.fromFile(Path.of("link-oauth-client.json"))

val resp = client.otp().send(
    SendOtpRequest.builder().phone("+85251234567").code("123456").build(),
)
println("${resp.requestId()} ${resp.status()} ${resp.templateUsed() ?: "-"}")

try {
    client.receipts().create(request) // key derived from request.externalId
} catch (e: RecipientNotFoundException) {
    // the recipient is not a Link user
}
```

Calls are blocking. From coroutines, run them on `Dispatchers.IO`
(`withContext(Dispatchers.IO) { client.otp().send(req) }`).

## Credentials File

When you create (or rotate) an OAuth client in Console, you download a JSON
key file with this format:

```json
{
  "type": "link_oauth_client",
  "client_id": "your-client-id",
  "private_key": "-----BEGIN PRIVATE KEY-----\n...\n-----END PRIVATE KEY-----",
  "token_url": "https://api.example.com/oauth/v1/token",
  "api_base_url": "https://api.example.com",
  "issuer": "https://api.example.com",
  "environment": "live",
  "project_id": "my-project-a1b2c3"
}
```

- `private_key` is a PKCS#8 Ed25519 private key in PEM form. It is issued once at
  key creation; Console keeps only the public key. Treat it like a password.
- `token_url` and `issuer` are optional; they default to `api_base_url + "/oauth/v1/token"`
  and `api_base_url`.
- `api_base_url` and `token_url` must be `http` or `https` URLs with a host and without a
  fragment; user info and a numeric port are allowed.
- Host names with `_` (for example a docker-compose service `http://sdk_api_gw:8080`) cannot
  be used, unlike with the Go SDK: the JDK HTTP client (`java.net.http`, Java 17 through 27)
  accepts only RFC 2396 host names (letters, digits, `-` and `.`) and refuses to build a
  request for any other host. The SDK therefore throws `ConfigException` ("host name is not
  supported by java.net.http") when the client is built, instead of failing every request.
  Use a DNS alias without `_` (for example a docker-compose network alias) or an IP address.
  The same applies to the base URL override and to the Login `issuer` and `apiBaseUrl`.
- The SDK never logs or prints `private_key`; `LinkClient.toString()` omits it.
- `client.credentialsInfo()` returns the non-secret fields (type, client id,
  project id, environment, API base URL).

`LinkClient.fromJson(String)` accepts the same contents, for example from a
secret manager. Build without a key file:

```java
LinkClient client = LinkClient.builder("your-client-id", System.getenv("LINK_PRIVATE_KEY"),
        "https://api.example.com")
    .timeout(Duration.ofSeconds(10))
    .build();
```

### Authentication flow

On the first call for a scope (and when the cached token is within 30 seconds of
expiry, or after a `401`), the SDK signs a short-lived assertion with your key,
exchanges it at `token_url` for an app access token and caches it. OTP uses
`scope=otp`, payments `scope=payments` and receipts `scope=receipts`; each scope has
its own cache, so an OTP-only client never needs payments permission. Concurrent
callers share one token request per scope.

An `access_token` that cannot be sent as a header value (whitespace, CR, LF, other control
characters or non-ASCII) is an `AuthenticationException` whose message and body omit the
token; nothing is cached or sent with it. `expires_in` is capped at ten years; a negative or
non-integer value means the token is used for the current call only.

## OTP

```java
SendOtpResponse resp = client.otp().send(SendOtpRequest.builder()
    .phone("85251234567")          // sent as "+85251234567"
    .code("123456")
    .templateId("welcome")         // optional
    .variable("name", "Alex")      // optional template substitution
    .build());
```

- `phone` is accepted with or without `+` and sent as `+<digits>`.
- `locale`: `OtpLocale.RUSSIAN` (`ru`), `ENGLISH` (`en`), `KAZAKH` (`kk`), `UZBEK` (`uz`).
- `templateId` selects a template; `variables` fill `{{name}}` style placeholders.
  `{{code}}` is filled from `code`.
- The response reports `templateUsed()` and `localeUsed()` (`null` when not reported).

## Login and Mini Apps UserInfo

Pass a **user access token** per call:

```java
// Login: access token from the user's completed Login authorization flow.
LoginUserInfo info = client.login().getUserInfo(loginAccessToken, verifiedSessionSub);
if (info.phoneNumber() != null) {
    // Use it for the authorized operation; do not log it.
}

// Mini Apps: the accessToken returned by LinkMiniApp.init() (the ma_ token).
MiniAppUserInfo mini = client.miniApps().getUserInfo(miniAppAccessToken, verifiedMiniAppSessionSub);
```

The expected subject is optional (`getUserInfo(token)`); when given, a different
`sub` is an `InvalidResponseException`. The API returns only currently authorized
fields: `phoneNumber()` is `null` when unavailable and `phoneNumberVerified()` is a
separate nullable `Boolean`. Login returns `name`, `preferredUsername`, `picture`;
Mini Apps returns an optional `profile()` (`name`, `username`, `avatarUrl`).

UserInfo calls `GET /oauth/v1/userinfo` or `GET /miniapps/v1/userinfo` at
`api_base_url` with only the supplied bearer; app credentials are never sent. The
origin must be HTTPS (HTTP only on loopback). The SDK never caches user tokens or
phone data, follows redirects, sends cookies or retries UserInfo. It rejects
malformed or oversized responses (64 KiB) and keeps raw response data out of
exceptions. A rejected or expired user token (401) or a missing scope (403) is an
`AuthenticationException`.

## Verify a Login ID token on your backend

```java
// Reuse one LoginClient; configure only your backend's public Login client ids.
LoginClient login = LoginClient.create(LoginConfig.builder()
    .issuer("https://api-sdk.linkmessenger.me")
    .apiBaseUrl("https://api-sdk-fr.linkmessenger.me") // optional regional origin
    .clientIds("YOUR_IOS_LOGIN_CLIENT_ID", "YOUR_ANDROID_LOGIN_CLIENT_ID")
    .build());

// savedChallenge was created by YOUR backend before sign-in and consumed once.
IdTokenClaims identity = login.verifyIdToken(idToken, savedChallenge.nonce());
LoginUserInfo profile = login.getUserInfo(loginAccessToken, identity.subject());
if (DeviceTrust.MISMATCH.equals(identity.deviceTrust())) {
    // apply your own policy
}
```

`verifyIdToken` checks the EdDSA signature and `kid`, the issuer, exactly one
allowed audience, a matching `azp`, the subject, `iat`/`exp`/optional `nbf`
(30-second tolerance) and the expected nonce. `IdTokenClaims` has `issuer`,
`subject`, `clientId`, `nonce`, `issuedAt`, `expiresAt` (`Instant`) and
`deviceTrust` (`verified`, `unlocked`, `mismatch`, `none`, or another lowercase
value; `null` when the token does not carry it).

Rejected identity is an `InvalidIdTokenException`; unavailable discovery or signing
keys are a `LoginKeySourceException`; invalid configuration is an
`InvalidLoginConfigException`. Only configured API origins supply discovery and
JWKS. A shared five-minute key cache coalesces loads, unknown-key refreshes are
limited to once per 30 seconds and a failed load can retry after one second.
Requests use a five-second limit with no redirects or cookies. No app private key
is needed.

Generate the nonce on your backend with `SecureRandom` (32 bytes, unpadded
base64url), save it in a short-lived one-use challenge and pass it to native
sign-in. Allowed nonce format is 32-256 base64url characters. The expected nonce
must come from saved server state, never from the incoming JWT.

## Online receipts

**Beta.** Receipts work once Link enables them for your project; until then every call is
refused with `MerchantNotEnabledException`. Test credentials issue test receipts, which have no
public check page. Sending by phone needs a separate permission (`PhoneSendNotAllowedException`);
a receipt sent by phone waits in `awaiting_consent` until the buyer allows receipts from you.
Delivery is asynchronous: the delivery status goes through `pending`, `awaiting_consent`,
`queued`, `sent`, `delivered`, `read` or `failed`.

`client.receipts()` (types in `me.linkmessenger.console.receipts`) requests only
`scope=receipts`.

```java
CreateReceiptRequest request = CreateReceiptRequest.builder()
    .externalId("order-42")
    .kind(ReceiptKind.SALE)
    .phone("+15555550100")          // or .miniappSubject(new MiniappSubject(appId, sub))
    .currency("USD")
    .locale("en-US")
    .addLine(new Line("Green tea", null, 2, 450, 900))
    .build();
try {
    ReceiptRef ref = client.receipts().create(request);
} catch (RecipientNotFoundException e) {
    // the recipient is not a Link user
} catch (RecipientLimitException | SenderNotReadyException e) {
    // not sent; try again later with the same key
}
```

`get(id)` and `getByExternalId(externalId)` return a `Receipt` including
`deliveryStatus()` and `deliveryError()` (for example `PRICE_NOT_SET`).
`markInvoicePaid` and `cancelInvoice` take a request with exactly one of
`receiptId` or `externalId`. Amounts are `long` minor units (decimal strings on the
wire). `currency` (ISO 4217, upper case, such as `USD`) and `locale` (a BCP 47 tag such
as `en-US`) are required; without them `create` throws `ValidationException` before any
I/O. Responses never contain the recipient phone.

`create`, `markInvoicePaid` and `cancelInvoice` always send an `Idempotency-Key`
(1-128 letters, digits, `_`, `-`, `:`), and the SDK never invents a random one, so a
retry cannot silently create a duplicate receipt. `create` needs your own key or an
`externalId`; with only `externalId` the key is `ext-` plus the first 40 hex
characters of the SHA-256 of the external id (for `order-42`:
`ext-3bf8b157c4238eefe5ae4a66eca81c6b887d4dce`). With neither, it throws
`ValidationException` before any I/O. Without a key, `markInvoicePaid` uses
`paid-<receiptId>` and `cancelInvoice` uses `cancel-<receiptId>` (`paid-ext-...` /
`cancel-ext-...` when only `externalId` is given). The service stores the key of
`create` for 24 hours; mark-paid and cancel are idempotent by state.

Refusals are `ReceiptResultException` subclasses (all extend `ApiException`):
`ReceiptIdempotencyConflictException`, `RecipientNotFoundException`,
`RecipientLimitException`, `MerchantNotEnabledException`,
`PhoneSendNotAllowedException`, `MiniappNotInProjectException`,
`InvalidTotalsException`, `RefNotFoundException`, `RefundExceedsTotalException`,
`SenderNotReadyException` (create) and `ReceiptNotFoundException`,
`NotInvoiceException`, `InvoiceClosedException` (mark-paid, cancel). `getResult()`
is the full wire code, `getCode()` the short code and `getReceipt()` the receipt
when attached. A refusal is final and is never retried, even with HTTP 429 or 503
(`RecipientLimitException`, `SenderNotReadyException`): try again later with the same
key. Gateway errors without a result code (408, 429, 5xx) are retried with the same key.
An `ApiException` with HTTP 409 and no result code means the receipt cannot be changed
any more (its refund limit is reached). See
[examples/ReceiptsCreateSale.java](examples/ReceiptsCreateSale.java),
[examples/ReceiptsRefund.java](examples/ReceiptsRefund.java) and
[examples/ReceiptsInvoice.java](examples/ReceiptsInvoice.java).

## Mini Apps merchant payments

`client.payments()` (types in `me.linkmessenger.console.payments`) requests only
`scope=payments`.

```java
// client is created from a Test key file. Ids and buyerSub come from saved backend state.
CreateOrderResponse created = client.payments().createOrder(CreateOrderRequest.builder()
    .appId(appId)
    .operationId(savedCreateOperationId)
    .merchantOrderId(merchantOrderId)
    .buyerSub(verifiedBuyerSub)
    .product(new ProductSnapshot("coins-100", 1, "100 coins", ProductKind.CONSUMABLE))
    // currency and method: the values your Mini App is enabled for in Link Console.
    .payment(new PaymentTerms(1250, currency, method))
    .testOutcome(TestOutcome.SUCCESS)
    .build());
if (!created.result().equals(CreateOrderResultCode.OK)) {
    // A business refusal; checkout() can be null.
}
String orderId = created.checkout().order().orderId();
Order current = client.payments().getOrder(GetOrderRequest.builder()
    .appId(appId).orderId(orderId).build()).order();
```

`getOrderByMerchantReference`, `cancelOrder` and `recordFulfillment` follow the same
pattern. int64 amounts, versions and revisions are `long`, decimal strings on the
wire; timestamps are `Instant` and an absent `paidAt()` is `null`. Result codes and
statuses are open enums: compare with `equals`, and `value()` keeps a code this SDK
version does not know.

```java
// Only after a PAID order and your durable grant/receipt transaction has committed:
RecordFulfillmentResponse ack = client.payments().recordFulfillment(RecordFulfillmentRequest.builder()
    .appId(appId).orderId(paid.orderId()).operationId(savedFulfillmentOperationId)
    .receiptId(committedReceiptId).sku(paid.product().sku())
    .productVersion(paid.product().version()).buyerSub(paid.buyerSub())
    .build());
```

The backend obtains `buyer_sub` from its authenticated, verified Mini App session
and computes the product snapshot and price itself; never trust a buyer identity
or price from Mini App JavaScript. Native checkout belongs to the Link host and the
user's Link session; merchant OAuth cannot replace it. Mini App payment access is a
separate per-app Test/Live grant; a scope alone does not grant access.

Persist the complete mutation request **before** sending it, including a nonzero
UUID `operation_id`. Use a distinct UUID per create, cancel or fulfillment and reuse
the same UUID with an identical body after timeouts or restarts. The SDK does not
generate this business key and sends no `Idempotency-Key` header for payments.

HTTP 200 means the request was processed, not that the purchase succeeded: inspect
`result()`. Business refusals are never retried. `checkout()` can be absent on a
create refusal and `order()` on a cancel or fulfillment idempotency conflict. Poll
the order for authoritative state; cancellation is not a refund. A missing order is
HTTP 404 (`ApiException`).

## Idempotency

OTP and receipts use the `Idempotency-Key` header (receipts derive it from the external id or receipt id, see above); payments use their required
`operation_id`. Pass a stable business key for production retries:

```java
client.otp().send(request, "signup:user-123:attempt-1");
```

Without a key, the SDK generates one (`LinkClient.newIdempotencyKey()`) for an OTP
call and reuses it across internal retries. Use explicit keys when a retry can
happen outside the current process.

## HTTP client, timeouts and retries

```java
LinkClient client = LinkClient.fromFile(path, ClientOptions.builder()
    .httpClient(HttpClient.newBuilder().proxy(ProxySelector.of(proxyAddress)).build())
    .timeout(Duration.ofSeconds(10))                 // per attempt, including the body; ZERO = none
    .retry(new RetryConfig(2, Duration.ofMillis(100), Duration.ofSeconds(2))) // the defaults
    .userAgentSuffix("my-backend/1.4")
    .build());
```

- The default client never follows redirects. Responses are capped at 1 MiB.
- Retries apply only to calls with an idempotency key or a body-level operation id
  (and reads): transport failures and HTTP 408, 429, 500, 502, 503, 504, plus 409
  `IDEMPOTENCY_KEY_CONFLICT` with reason `request_in_progress`. A business refusal
  (an answer with a `result` code and no error code, such as a receipts refusal) is
  final and never retried, even with 429 or 503. Backoff is exponential with jitter.
  `noRetries()` disables them.
- A `401` from an API refreshes the token once and resends.
- `userAgentSuffix` must be printable ASCII after trimming; CR, LF, other control characters
  or non-ASCII throw `ConfigException` when the option is set.

## Errors

All exceptions are unchecked and extend `LinkException`. Malformed server answers (wrong
JSON types, out-of-range numbers, bad timestamps, invalid tokens) never escape as other
runtime exceptions.

| Exception | When |
| --- | --- |
| `ApiException` | Non-2xx answer: `getStatusCode()`, `getCode()`, `getApiMessage()`, `getDetails()`, `getRequestId()`, `getBody()` |
| `AuthenticationException` | Authentication codes (invalid token, insufficient scope, unauthenticated, permission denied), usually 401/403 |
| `RateLimitException` | Rate-limit codes, usually 429; `getRetryAfter()` |
| `IdempotencyException` | `IDEMPOTENCY_KEY_CONFLICT` |
| `ConnectionException` | Network failure, timeout or interruption; a request the JDK refuses to build (its message never echoes header values) |
| `ValidationException` | Invalid request, rejected before any I/O |
| `ConfigException` | Invalid credentials or options |
| `InvalidResponseException` | A 2xx answer that breaks the contract |

```java
try {
    client.otp().send(request);
} catch (RateLimitException e) {
    // retry later
} catch (AuthenticationException e) {
    // credentials or token problem
} catch (ApiException e) {
    log.warn("code={} status={} request_id={}", e.getCode(), e.getStatusCode(), e.getRequestId());
}
```

## Examples

`examples/` holds runnable programs (compiled with the tests). The receipts examples also
read an optional `LINK_API_BASE_URL`, for example a local mock server.

- `SendOtp` — `LINK_KEY_FILE`, `LINK_PHONE`.
- `ReceiptsCreateSale` (`receipts-create-sale`) — sends a sale receipt and reads it back
  (beta); `LINK_KEY_FILE`.
- `ReceiptsRefund` (`receipts-refund`) — refunds part of an issued receipt (beta);
  `LINK_KEY_FILE`, `LINK_RECEIPT_ID`.
- `ReceiptsInvoice` (`receipts-invoice`) — issues an invoice and marks it paid (beta);
  `LINK_KEY_FILE`.
- `MiniAppPayments` — creates, reads, looks up and cancels a Test order; refuses a
  non-`test` key file; `LINK_TEST_KEY_FILE`, `LINK_APP_ID`, `LINK_VERIFIED_BUYER_SUB`,
  `LINK_MERCHANT_ORDER_ID`, `LINK_PAYMENT_CURRENCY`, `LINK_PAYMENT_METHOD` and distinct
  persisted `LINK_CREATE_OPERATION_ID` / `LINK_CANCEL_OPERATION_ID` UUIDs.

## Development

```sh
mvn -B verify
```

runs the tests against a local fake server, compiles with `-Xlint:all -Werror`,
builds javadoc with doclint and runs checkstyle. See [RELEASING.md](RELEASING.md).

## License

MIT. See [LICENSE](LICENSE).
