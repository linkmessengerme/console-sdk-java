package me.linkmessenger.console.internal;

import java.io.ByteArrayOutputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import me.linkmessenger.console.ConnectionException;

/** Sends a request with an overall deadline and a bounded response body. */
public final class Http {
    /** Body limit of product and token responses. */
    public static final int MAX_BODY = 1 << 20;

    private Http() {
    }

    /**
     * Whether every character is printable ASCII ({@code 0x20}-{@code 0x7E}), so the text is a safe header value;
     * an empty string qualifies. CR, LF, other control characters and non-ASCII do not.
     *
     * @param value the value
     * @return whether it is safe
     */
    public static boolean isPrintableAscii(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x20 || c > 0x7E) {
                return false;
            }
        }
        return true;
    }

    /**
     * The exception for an {@link IllegalArgumentException} thrown while building a request. Its message never
     * contains the JDK message, which may echo a header value such as a bearer token, and it has no cause.
     *
     * @param failure the failure prefix; it must not contain secrets
     * @return the exception to throw
     */
    public static ConnectionException invalidRequest(String failure) {
        return new ConnectionException(failure + ": invalid HTTP request");
    }

    /**
     * Sends a request. The deadline covers connecting, sending and reading the whole body.
     *
     * @param client the HTTP client
     * @param request the request
     * @param limit at most this many body bytes are kept; the rest is not read
     * @param skipDeclaredOversize when {@code true} and {@code Content-Length} exceeds {@code limit}, the body is
     *     not read at all and a zero-filled array of {@code limit} bytes is returned (callers must then reject
     *     any body longer than {@code limit - 1})
     * @param timeout the overall deadline, or {@code null} or zero for none
     * @param failure the message of the {@link ConnectionException}; it must not contain secrets
     * @param keepCause whether to attach the underlying exception as the cause
     * @return the response with the (possibly truncated) body
     * @throws ConnectionException on network failure, timeout or interruption
     */
    public static HttpResponse<byte[]> send(HttpClient client, HttpRequest request, int limit,
            boolean skipDeclaredOversize, Duration timeout, String failure, boolean keepCause) {
        CompletableFuture<HttpResponse<byte[]>> future;
        try {
            future = client.sendAsync(request, info -> new LimitedSubscriber(limit, skipDeclaredOversize, info));
        } catch (IllegalArgumentException e) {
            // The JDK message may echo a header value: drop it.
            throw invalidRequest(failure);
        } catch (RuntimeException e) {
            throw new ConnectionException(failure, keepCause ? e : null);
        }
        try {
            if (timeout == null || timeout.isZero() || timeout.isNegative()) {
                return future.get();
            }
            return future.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new ConnectionException(failure + ": interrupted");
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new ConnectionException(failure + ": timed out");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new ConnectionException(failure, keepCause ? cause : null);
        }
    }

    /** Collects up to {@code limit} bytes, then cancels the rest of the body. */
    static final class LimitedSubscriber implements HttpResponse.BodySubscriber<byte[]> {
        private final int limit;
        private final boolean declaredTooLarge;
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private final CompletableFuture<byte[]> result = new CompletableFuture<>();
        private Flow.Subscription subscription;

        LimitedSubscriber(int limit, boolean skipDeclaredOversize, HttpResponse.ResponseInfo info) {
            this.limit = limit;
            boolean tooLarge = false;
            try {
                OptionalLong length = info.headers().firstValueAsLong("Content-Length");
                tooLarge = length.isPresent() && length.getAsLong() > limit;
            } catch (NumberFormatException e) {
                tooLarge = false;
            }
            this.declaredTooLarge = skipDeclaredOversize && tooLarge;
        }

        @Override
        public CompletionStage<byte[]> getBody() {
            return result;
        }

        @Override
        public void onSubscribe(Flow.Subscription s) {
            subscription = s;
            if (declaredTooLarge) {
                // Too large by its own declaration: report it as a full (truncated) body without reading it.
                s.cancel();
                result.complete(new byte[limit]);
                return;
            }
            s.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(List<ByteBuffer> items) {
            if (result.isDone()) {
                return;
            }
            for (ByteBuffer buffer : items) {
                int room = limit - out.size();
                int n = Math.min(room, buffer.remaining());
                byte[] chunk = new byte[n];
                buffer.get(chunk);
                out.write(chunk, 0, n);
                if (out.size() >= limit) {
                    subscription.cancel();
                    result.complete(out.toByteArray());
                    return;
                }
            }
        }

        @Override
        public void onError(Throwable throwable) {
            result.completeExceptionally(throwable);
        }

        @Override
        public void onComplete() {
            result.complete(out.toByteArray());
        }
    }
}
