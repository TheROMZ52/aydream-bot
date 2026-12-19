package ir.aydream.client;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AydreamApiServiceTest {
    private HttpServer server;
    private int port;
    private AydreamApiService service;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/fast", exchange -> reply(exchange, 200, "fast", 0));
        server.createContext("/slow", exchange -> reply(exchange, 200, "slow", 400));
        server.createContext("/boom", exchange -> reply(exchange, 500, "boom", 0));
        server.start();
        port = server.getAddress().getPort();
        service = new AydreamApiService(HttpClient.newHttpClient(), Runnable::run);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static void reply(com.sun.net.httpserver.HttpExchange exchange, int status, String body, long delayMs) throws java.io.IOException {
        try {
            if (delayMs > 0) Thread.sleep(delayMs);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        try {
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        } finally {
            exchange.close();
        }
    }

    private HttpRequest get(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(5)).GET().build();
    }

    @Test
    void deliversSuccessfulResponse() throws Exception {
        List<AydreamApiResult> results = new CopyOnWriteArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        service.send("c", get("/fast"), r -> { results.add(r); done.countDown(); });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals(AydreamApiResult.Kind.OK, results.get(0).kind());
        assertEquals("fast", results.get(0).body());
    }

    @Test
    void reportsHttpErrors() throws Exception {
        List<AydreamApiResult> results = new CopyOnWriteArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        service.send(null, get("/boom"), r -> { results.add(r); done.countDown(); });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals(AydreamApiResult.Kind.HTTP_ERROR, results.get(0).kind());
        assertEquals(500, results.get(0).status());
    }

    @Test
    void newerRequestOnSameChannelWins() throws Exception {
        List<String> bodies = new CopyOnWriteArrayList<>();
        CountDownLatch fast = new CountDownLatch(1);
        service.send("status", get("/slow"), r -> bodies.add(r.body()));
        service.send("status", get("/fast"), r -> { bodies.add(r.body()); fast.countDown(); });
        assertTrue(fast.await(5, TimeUnit.SECONDS));
        Thread.sleep(800);
        assertEquals(List.of("fast"), bodies);
    }

    @Test
    void requestsWithoutChannelAreNeverSuperseded() throws Exception {
        List<String> bodies = new CopyOnWriteArrayList<>();
        CountDownLatch both = new CountDownLatch(2);
        service.send(null, get("/slow"), r -> { bodies.add(r.body()); both.countDown(); });
        service.send(null, get("/fast"), r -> { bodies.add(r.body()); both.countDown(); });
        assertTrue(both.await(5, TimeUnit.SECONDS));
        assertEquals(2, bodies.size());
    }

    @Test
    void invalidateAllDropsInFlightResponses() throws Exception {
        List<String> bodies = new CopyOnWriteArrayList<>();
        service.send("c", get("/slow"), r -> bodies.add(r.body()));
        service.invalidateAll();
        Thread.sleep(900);
        assertTrue(bodies.isEmpty());
    }

    @Test
    void cancelDropsChannelResponse() throws Exception {
        List<String> bodies = new CopyOnWriteArrayList<>();
        service.send("c", get("/slow"), r -> bodies.add(r.body()));
        service.cancel("c");
        Thread.sleep(900);
        assertTrue(bodies.isEmpty());
    }

    @Test
    void closedPortIsOffline() throws Exception {
        int closed = port;
        server.stop(0);
        List<AydreamApiResult> results = new CopyOnWriteArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + closed + "/fast"))
            .timeout(Duration.ofSeconds(5)).GET().build();
        service.send("c", request, r -> { results.add(r); done.countDown(); });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals(AydreamApiResult.Kind.OFFLINE, results.get(0).kind());
    }

    @Test
    void nullRequestDeliversInvalid() {
        List<AydreamApiResult> results = new CopyOnWriteArrayList<>();
        service.send("c", null, results::add);
        assertEquals(AydreamApiResult.Kind.INVALID_REQUEST, results.get(0).kind());
    }
}
