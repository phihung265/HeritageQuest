package vn.hq.catalog;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class ProgressClientTest {
    private final AtomicInteger calls = new AtomicInteger();
    private HttpServer server;
    private ProgressClient client;

    @BeforeEach void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        client = new ProgressClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach void stop() { server.stop(0); }

    private void reply(int firstStatus, String firstBody, String nextBody) {
        server.createContext("/api/v1/progress/", exchange -> {
            try (exchange) {
                boolean first = calls.incrementAndGet() == 1 || nextBody == null;
                byte[] bytes = (first ? firstBody : nextBody).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(first ? firstStatus : 200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
    }

    @Test void transientOutageKeepsCompletions() {
        reply(503, "{}", """
            {"success":true,"data":{"tourId":"t","quests":[{"questId":"q","status":"COMPLETED"}]}}
            """);
        assertEquals(Set.of("q"), client.completed("guest", "t"));
        assertEquals(2, calls.get());
    }

    @Test void verificationDoesNotExceedCheckinBudget() {
        reply(503, "{}", "{}");
        assertEquals(503, assertThrows(Fault.class, () -> client.completedForVerification("guest","t")).status);
        assertEquals(1, calls.get());
    }

    @Test void slowVerificationReadsProgressOnce() {
        server.createContext("/api/v1/progress/", exchange -> {
            try (exchange) {
                calls.incrementAndGet();
                try {
                    Thread.sleep(1800);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                byte[] bytes = """
                        {"success":true,"data":{"tourId":"t","quests":[{"questId":"q","status":"COMPLETED"}]}}
                        """.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        assertEquals(Set.of("q"), client.completedForVerification("guest", "t"));
        assertEquals(1, calls.get());
    }

    @Test void persistentOutageDoesNotGrantAccess() {
        reply(503, "{}", null);
        assertEquals(503, assertThrows(Fault.class, () -> client.unlocked("guest","content")).status);
        assertEquals(2, calls.get());
    }

    @Test void newMemberHasNoCompletions() {
        reply(404, """
            {"success":false,"error":{"code":"NOT_FOUND"}}
            """, "{}");
        assertTrue(client.completed("guest","t").isEmpty());
        assertEquals(1, calls.get());
    }

    @Test void unexpected404DoesNotLookLikeANewMember() {
        reply(404, "{}", "{}");
        assertEquals(502, assertThrows(Fault.class, () -> client.completed("guest","t")).status);
        assertEquals(1, calls.get());
    }
}
