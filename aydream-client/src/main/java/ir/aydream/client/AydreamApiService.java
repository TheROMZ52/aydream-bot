package ir.aydream.client;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * The single place where asynchronous HTTP calls are issued and completed.
 *
 * <ul>
 *   <li>Every result is delivered on the Minecraft main thread.</li>
 *   <li>Errors and timeouts are normalised into {@link AydreamApiResult}.</li>
 *   <li>A response is dropped if a newer request was issued on the same channel
 *       ("latest wins") or if {@link #invalidateAll()} ran after it was sent
 *       (for example the API URL or token changed, or the screen was closed).</li>
 * </ul>
 */
public final class AydreamApiService {
    private static final long HARD_TIMEOUT_SECONDS = 20L;

    private final HttpClient http;
    private final Executor mainThread;
    private final AtomicLong epoch = new AtomicLong();
    private final ConcurrentHashMap<String, AtomicLong> channels = new ConcurrentHashMap<>();

    public AydreamApiService(HttpClient http, Executor mainThread) {
        this.http = http;
        this.mainThread = mainThread;
    }

    /**
     * @param channel  requests on the same channel supersede each other; null means "never superseded"
     * @param request  the request to send; null delivers an INVALID_REQUEST result
     * @param callback invoked on the main thread unless the response became stale
     */
    public void send(String channel, HttpRequest request, Consumer<AydreamApiResult> callback) {
        long epochAtStart = epoch.get();
        long ticket = channel == null ? 0L : counter(channel).incrementAndGet();

        if (request == null) {
            deliver(channel, ticket, epochAtStart, AydreamApiResult.invalid("Invalid request"), callback);
            return;
        }

        CompletableFuture<HttpResponse<String>> future;
        try {
            future = http.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .orTimeout(HARD_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException error) {
            deliver(channel, ticket, epochAtStart, AydreamApiResult.fromError(error), callback);
            return;
        }

        future.whenComplete((response, error) -> {
            AydreamApiResult result = error != null
                ? AydreamApiResult.fromError(error)
                : AydreamApiResult.fromResponse(response);
            deliver(channel, ticket, epochAtStart, result, callback);
        });
    }

    /** Makes any in-flight request on this channel stale. */
    public void cancel(String channel) {
        counter(channel).incrementAndGet();
    }

    /** Makes every in-flight request stale (config change, screen closed). */
    public void invalidateAll() {
        epoch.incrementAndGet();
    }

    private void deliver(String channel, long ticket, long epochAtStart, AydreamApiResult result, Consumer<AydreamApiResult> callback) {
        mainThread.execute(() -> {
            if (epoch.get() != epochAtStart) return;
            if (channel != null && counter(channel).get() != ticket) return;
            try {
                callback.accept(result);
            } catch (RuntimeException error) {
                System.err.println("[Aydream] API callback failed: " + error);
            }
        });
    }

    private AtomicLong counter(String channel) {
        return channels.computeIfAbsent(channel, key -> new AtomicLong());
    }
}
