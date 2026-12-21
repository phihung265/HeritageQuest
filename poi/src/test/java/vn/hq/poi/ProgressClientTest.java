package vn.hq.poi;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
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

    @Test void persistentOutageDoesNotGrantAccess() {
        reply(503, "{}", null);
        assertEquals(503, assertThrows(Fault.class, () -> client.unlocked("guest","content")).status);
        assertEquals(2, calls.get());
    }

    @Test void retryRestoresAccessOnlyForTheMatchingContent() {
        reply(503, "{}", """
            {"success":true,"data":[{"contentId":"book-2"}]}
            """);
        assertTrue(client.unlocked("guest","book-2"));
        assertEquals(2, calls.get());
        assertFalse(client.unlocked("guest","book-1"));
    }

    @Test void invalidProgressDoesNotUnlock() {
        reply(200, """
            {"success":true,"data":{}}
            """, "{}");
        assertEquals(502, assertThrows(Fault.class, () -> client.unlocked("guest","book")).status);
    }
}
