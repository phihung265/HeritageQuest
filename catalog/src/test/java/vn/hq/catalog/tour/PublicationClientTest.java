package vn.hq.catalog.tour;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import vn.hq.catalog.Fault;
import static org.junit.jupiter.api.Assertions.*;

class PublicationClientTest {
    private static final String ACK =
            "{\"success\":true,\"data\":{\"tourId\":\"trip\",\"revision\":3,\"totalQuests\":1}}";
    private static final List<PublicationClient.Stage> STAGES =
            List.of(new PublicationClient.Stage("quest", "story"));
    private final AtomicInteger calls = new AtomicInteger();
    private HttpServer server;
    private String url;

    @BeforeEach void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach void stop() {
        server.stop(0);
    }

    private static void respond(HttpExchange exchange, int status, String text) throws IOException {
        try (exchange) {
            byte[] body = text.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    @Test void retryOnlySlowDefinitionWithIdenticalPayload() {
        var bodies = new CopyOnWriteArrayList<String>();
        server.createContext("/api/v1/pois", ex -> {
            calls.incrementAndGet();
            respond(ex, 200, "{\"success\":true,\"data\":[]}");
        });
        server.createContext("/internal/v1/progress/tours/trip/definition", ex -> {
            bodies.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (bodies.size() == 1) {
                try { Thread.sleep(1800); } catch (InterruptedException ignored) { return; }
            }
            respond(ex, 200, ACK);
        });
        var publication = new PublicationClient(url, url, Duration.ofSeconds(1), Duration.ofSeconds(6))
                .start("trip", 3);
        publication.points("owner");
        publication.define(STAGES);
        assertEquals(1, calls.get());
        assertEquals(2, bodies.size());
        assertEquals(bodies.getFirst(), bodies.getLast());
        assertTrue(bodies.getFirst().contains("\"revision\":3"));
    }

    @Test void temporaryPoiFailureRecovers() {
        server.createContext("/", ex -> {
            if (calls.incrementAndGet() == 1) respond(ex, 503, "{}");
            else respond(ex, 200, "{\"success\":true,\"data\":[]}");
        });
        assertTrue(new PublicationClient(url, url).start("trip", 3).points("owner").isArray());
        assertEquals(2, calls.get());
    }

    @Test void outageIsBoundedAndNamesFailedService() {
        server.createContext("/", ex -> { calls.incrementAndGet(); respond(ex, 504, "{}"); });
        var publication = new PublicationClient(url, url).start("trip", 3);
        Fault error = assertThrows(Fault.class, () -> publication.define(STAGES));
        assertEquals("PUBLICATION_PENDING", error.code);
        assertTrue(error.getMessage().contains("Progress"));
        assertEquals(2, calls.get());
    }

    @Test void wrongAcknowledgementIsNeverAccepted() {
        server.createContext("/", ex -> { calls.incrementAndGet(); respond(ex, 200, ACK.replace("trip", "other")); });
        var publication = new PublicationClient(url, url).start("trip", 3);
        assertEquals(502, assertThrows(Fault.class, () -> publication.define(STAGES)).status);
        assertEquals(1, calls.get());
    }

    @Test void revisionConflictIsNotRetried() {
        server.createContext("/", ex -> { calls.incrementAndGet(); respond(ex, 409, "{}"); });
        var publication = new PublicationClient(url, url).start("trip", 3);
        assertEquals(409, assertThrows(Fault.class, () -> publication.define(STAGES)).status);
        assertEquals(1, calls.get());
    }

    @Test void fractionalRevisionCannotBeTruncatedIntoAnAcknowledgement() {
        server.createContext("/", ex -> respond(ex, 200, ACK.replace(":3,", ":3.5,")));
        var publication = new PublicationClient(url, url).start("trip", 3);
        assertEquals(502, assertThrows(Fault.class, () -> publication.define(STAGES)).status);
    }
}
