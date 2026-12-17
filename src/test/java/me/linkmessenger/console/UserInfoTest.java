package me.linkmessenger.console;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import me.linkmessenger.console.FakeServer.Response;
import me.linkmessenger.console.login.LoginUserInfo;
import me.linkmessenger.console.miniapps.MiniAppUserInfo;
import me.linkmessenger.console.otp.SendOtpRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class UserInfoTest {
    private static final String LOGIN = "/oauth/v1/userinfo";
    private static final String MINI = "/miniapps/v1/userinfo";
    private static final String MINI_TOKEN = "ma_" + "x".repeat(43);
    private final FakeServer server = new FakeServer();
    private final TestKeys keys = TestKeys.generate();

    @AfterEach
    void close() {
        server.close();
    }

    private LinkClient client() {
        return TestSupport.builder(keys, server.url()).build();
    }

    private static Response json(String body) {
        return Response.json(200, body);
    }

    @Test
    void productsAndFreshFields() {
        CookieManager cookies = new CookieManager();
        HttpCookie cookie = new HttpCookie("session", "unrelated");
        cookie.setPath("/");
        cookies.getCookieStore().add(URI.create(server.url()), cookie);
        HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();
        AtomicInteger calls = new AtomicInteger();
        server.token("app-token");
        server.on("/sdk/v1/otp/send", r -> json("{}"));
        server.on(LOGIN, r -> calls.incrementAndGet() == 1
            ? json("{\"sub\":\"u1\",\"name\":\"Alex\",\"preferred_username\":\"alex\","
                + "\"picture\":\"https://img.example.test/a\",\"phone_number\":\"+85251234567\","
                + "\"phone_number_verified\":false}")
            : json("{\"sub\":\"u1\",\"phone_number_verified\":true}"));
        server.on(MINI, r -> json("{\"sub\":\"u1\",\"profile\":{\"name\":\"Alex\",\"username\":\"alex\","
            + "\"avatar_url\":\"https://img.example.test/a\"},\"phone_number\":\"+85251234567\"}"));
        LinkClient c = TestSupport.builder(keys, server.url()).httpClient(http).build();

        LoginUserInfo login = c.login().getUserInfo("user-token", "u1");
        assertEquals("Alex", login.name());
        assertEquals("alex", login.preferredUsername());
        assertEquals("https://img.example.test/a", login.picture());
        assertEquals("+85251234567", login.phoneNumber());
        assertEquals(Boolean.FALSE, login.phoneNumberVerified());

        MiniAppUserInfo mini = c.miniApps().getUserInfo(MINI_TOKEN, "u1");
        assertEquals("https://img.example.test/a", mini.profile().avatarUrl());
        assertEquals("+85251234567", mini.phoneNumber());
        assertNull(mini.phoneNumberVerified());

        LoginUserInfo fresh = c.login().getUserInfo("user-token");
        assertNull(fresh.phoneNumber());
        assertNull(fresh.phoneNumberVerified(), "verified is dropped without a phone");
        assertNull(fresh.name());

        for (FakeServer.Request r : server.requests()) {
            if (r.path().endsWith("userinfo")) {
                assertEquals("GET", r.method());
                assertNull(r.header("Cookie"), "UserInfo must not send cookies");
                assertEquals("no-store", r.header("Cache-Control"));
                assertEquals("application/json", r.header("Accept"));
                assertEquals(0, r.body().length);
            }
        }
        assertEquals("Bearer user-token", server.requests(LOGIN).get(0).header("Authorization"));
        assertEquals("Bearer " + MINI_TOKEN, server.requests(MINI).get(0).header("Authorization"));
        assertTrue(server.requests("/oauth/v1/token").isEmpty(), "UserInfo never mints app tokens");

        c.otp().send(SendOtpRequest.builder().phone("+85251234567").code("1234").build());
        String cookieHeader = server.requests("/sdk/v1/otp/send").get(0).header("Cookie");
        assertTrue(cookieHeader != null && cookieHeader.contains("session"),
            "the caller's client is used unchanged for product calls");
    }

    @Test
    void concurrentUsersDoNotChangeOtpToken() throws Exception {
        server.token("app-token");
        server.on("/sdk/v1/otp/send", r -> {
            assertEquals("Bearer app-token", r.header("Authorization"));
            return json("{\"request_id\":\"r1\",\"status\":\"queued\"}");
        });
        server.on(LOGIN, r -> json("{\"sub\":\"" + r.header("Authorization").substring(7) + "\"}"));
        LinkClient c = client();
        SendOtpRequest otp = SendOtpRequest.builder().phone("+85251234567").code("123456").build();
        c.otp().send(otp);
        List<Thread> threads = new ArrayList<>();
        List<Throwable> errors = new ArrayList<>();
        for (String sub : new String[] {"alice", "bob"}) {
            Thread t = new Thread(() -> {
                try {
                    assertEquals(sub, c.login().getUserInfo(sub, sub).sub());
                } catch (Throwable e) {
                    synchronized (errors) {
                        errors.add(e);
                    }
                }
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) {
            t.join();
        }
        assertTrue(errors.isEmpty(), errors.toString());
        c.otp().send(otp);
        assertEquals(1, server.requests("/oauth/v1/token").size());
    }

    @Test
    void httpFailureIsSanitizedAndNeverRetried() {
        for (int status : new int[] {401, 403, 429, 503, 302}) {
            try (FakeServer s = new FakeServer()) {
                s.on(LOGIN, r -> Response.json(status, "secret-token +85251234567")
                    .header("Location", "https://elsewhere.example.test"));
                LinkClient c = LinkClient.builder(TestKeys.CLIENT_ID, keys.privatePem(), s.url())
                    .retry(new RetryConfig(3, Duration.ofNanos(1), Duration.ofNanos(1))).build();
                ApiException e = assertThrows(ApiException.class, () -> c.login().getUserInfo("secret-token"));
                assertEquals(status, e.getStatusCode());
                assertEquals(1, s.requests(LOGIN).size(), "no retry for " + status);
                assertEquals(status == 401 || status == 403, e instanceof AuthenticationException);
                assertEquals(status == 429, e instanceof RateLimitException);
                assertFalse(e.getMessage().contains("secret-token"));
                assertFalse(e.getMessage().contains("+85251234567"));
                assertEquals(0, e.getBody().length);
            }
        }
    }

    @Test
    void redirectsAreNotFollowedEvenWithAFollowingClient() {
        server.on(LOGIN, r -> Response.json(302, "{}").header("Location", server.url() + "/elsewhere"));
        server.on("/elsewhere", r -> json("{\"sub\":\"u1\"}"));
        HttpClient following = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build();
        LinkClient c = TestSupport.builder(keys, server.url()).httpClient(following).build();
        ApiException e = assertThrows(ApiException.class, () -> c.login().getUserInfo("token"));
        assertEquals(302, e.getStatusCode());
        assertTrue(server.requests("/elsewhere").isEmpty());
    }

    @Test
    void rejectsBadResponses() {
        String[] bodies = {"{}", "null", "[]", "{\"sub\":123}", "{\"sub\":\"other\"}", "{\"sub\":\"u1\",\"name\":{}}",
            "{\"sub\":\"u1\",\"phone_number\":123}", "{\"sub\":\"u1\",\"phone_number\":\"85251234567\"}",
            "{\"sub\":\"u1\",\"phone_number_verified\":\"true\"}", "not-json",
            "{\"sub\":\"u1\",\"extra\":\"" + "x".repeat(64 * 1024) + "\"}", "{\"sub\":\"" + "s".repeat(256) + "\"}"};
        LinkClient c = client();
        for (String body : bodies) {
            server.on(LOGIN, r -> json(body));
            assertThrows(InvalidResponseException.class, () -> c.login().getUserInfo("token", "u1"),
                "accepted body of length " + body.length());
        }
        server.on(LOGIN, r -> Response.of(200, "application/json", new byte[] {'"', (byte) 0xff, '"'}));
        assertThrows(InvalidResponseException.class, () -> c.login().getUserInfo("token"));
        for (String body : new String[] {"{\"sub\":\"u1\",\"profile\":[]}",
            "{\"sub\":\"u1\",\"profile\":{\"avatar_url\":123}}"}) {
            server.on(MINI, r -> json(body));
            assertThrows(InvalidResponseException.class, () -> c.miniApps().getUserInfo(MINI_TOKEN));
        }
        server.on(LOGIN, r -> Response.of(200, "text/html", "{\"sub\":\"u1\"}".getBytes(StandardCharsets.UTF_8)));
        assertThrows(InvalidResponseException.class, () -> c.login().getUserInfo("token"));
        server.on(LOGIN, r -> Response.of(200, "application/json; charset=utf-8",
            "{\"sub\":\"u1\"}".getBytes(StandardCharsets.UTF_8)));
        assertEquals("u1", c.login().getUserInfo("token").sub());
    }

    @Test
    void inputValidationBeforeIo() {
        LinkClient c = client();
        for (String token : new String[] {"", "Bearer token", "token\r\nHeader: value", "x".repeat(8193), null}) {
            assertThrows(ValidationException.class, () -> c.login().getUserInfo(token));
        }
        for (String token : new String[] {"oauth-token", "ma_" + "x".repeat(42), "ma_" + "x".repeat(42) + "!", null}) {
            assertThrows(ValidationException.class, () -> c.miniApps().getUserInfo(token));
        }
        ValidationException subject = assertThrows(ValidationException.class, () -> c.login().getUserInfo("token", ""));
        assertTrue(subject.getMessage().contains("expected subject"));
        assertThrows(ValidationException.class, () -> c.miniApps().getUserInfo(MINI_TOKEN, "s".repeat(256)));
        for (String base : new String[] {"http://api.example.test", "https://user:password@api.example.test",
            "https://regional-api.example.test/prefix", "https://regional-api.example.test?key=secret"}) {
            LinkClient unsafe = LinkClient.builder(TestKeys.CLIENT_ID, keys.privatePem(), base).build();
            ConfigException e = assertThrows(ConfigException.class, () -> unsafe.login().getUserInfo("token"), base);
            assertTrue(e.getMessage().contains("trusted HTTPS API origin"));
        }
        assertTrue(server.requests().isEmpty());
    }

    @Test
    void networkFailureAndTimeoutAreSanitized() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        LinkClient closed = LinkClient.builder(TestKeys.CLIENT_ID, keys.privatePem(), "http://127.0.0.1:" + port).build();
        ConnectionException e = assertThrows(ConnectionException.class,
            () -> closed.login().getUserInfo("secret-token"));
        assertFalse(e.getMessage().contains("secret-token"));
        assertNull(e.getCause());

        server.on(LOGIN, r -> {
            Thread.sleep(2000);
            return json("{\"sub\":\"u1\"}");
        });
        LinkClient slow = TestSupport.builder(keys, server.url()).timeout(Duration.ofMillis(100)).build();
        ConnectionException timeout = assertThrows(ConnectionException.class, () -> slow.login().getUserInfo("token"));
        assertTrue(timeout.getMessage().contains("timed out"));
        assertInstanceOf(LinkException.class, timeout);
    }
}
