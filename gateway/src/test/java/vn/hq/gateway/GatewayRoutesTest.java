package vn.hq.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.*;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutesTest {
    private static final Map<String, HttpServer> servers = new HashMap<>();
    private static final ObjectMapper json = new ObjectMapper();
    private static final String secret = UUID.randomUUID().toString();
    private static final String mobileOrigin = "https://mobile.example.test";

    @Autowired WebTestClient client;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) throws IOException {
        registry.add("JWT_SECRET", () -> secret);
        registry.add("UI_ORIGIN", () -> "http://localhost:5173, " + mobileOrigin);
        for (String service : List.of("POI", "TOUR", "CHECKIN", "PROGRESS", "REWARD")) {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servers.put(service, server);
            server.createContext("/", exchange -> {
                try (exchange) {
                    var headers = exchange.getRequestHeaders();
                    var reply = new HashMap<String, Object>();
                    reply.put("service", service);
                    reply.put("uri", exchange.getRequestURI().toString());
                    reply.put("method", exchange.getRequestMethod());
                    reply.put("user", headers.getFirst("X-User-Id"));
                    reply.put("role", headers.getFirst("X-User-Role"));
                    reply.put("hasBearer", headers.containsKey("Authorization"));
                    reply.put("key", headers.getFirst("Idempotency-Key"));
                    reply.put("body", new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                    byte[] bytes = json.writeValueAsBytes(reply);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, bytes.length);
                    exchange.getResponseBody().write(bytes);
                }
            });
            server.start();
            registry.add(service + "_URL", () -> "http://127.0.0.1:" + server.getAddress().getPort());
        }
    }

    @AfterAll
    static void stopServers() { servers.values().forEach(server -> server.stop(0)); }

    private static String touristToken() throws JOSEException {
        var claims = new JWTClaimsSet.Builder().issuer("heritagequest").audience("heritagequest-api")
                .subject("route-test").claim("role", "TOURIST")
                .expirationTime(Date.from(Instant.now().plusSeconds(300))).build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(secret));
        return jwt.serialize();
    }

    @ParameterizedTest
    @CsvSource({"pois,POI", "tours,TOUR", "quests,TOUR", "progress,PROGRESS", "rewards,REWARD"})
    void routesReadRequests(String scope, String service) throws JOSEException {
        String uri = "/api/v1/" + scope + "/sample?page=2";
        client.get().uri(uri).header("Authorization", "Bearer " + touristToken())
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.service").isEqualTo(service)
                .jsonPath("$.uri").isEqualTo(uri);
    }

    @Test
    void forwardsCheckinWithVerifiedIdentityAndOriginalPayload() throws JOSEException {
        String key = UUID.randomUUID().toString();
        String body = "{\"tourId\":\"tour-101\",\"questId\":\"quest-201\"}";
        client.post().uri("/api/v1/checkin/verify").header("Authorization", "Bearer " + touristToken())
                .header("Idempotency-Key", key).header("X-User-Id", "ignored")
                .header("X-User-Role", "ignored").contentType(MediaType.APPLICATION_JSON).bodyValue(body)
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.service").isEqualTo("CHECKIN").jsonPath("$.method").isEqualTo("POST")
                .jsonPath("$.user").isEqualTo("route-test").jsonPath("$.role").isEqualTo("TOURIST")
                .jsonPath("$.hasBearer").isEqualTo(false).jsonPath("$.key").isEqualTo(key)
                .jsonPath("$.body").isEqualTo(body);
    }

    @Test
    void acceptsConfiguredMobileOriginWithSpaceAfterComma() {
        client.options().uri("/api/v1/checkin/verify").header("Origin", mobileOrigin)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,content-type,idempotency-key")
                .exchange().expectStatus().isOk().expectHeader().valueEquals("Access-Control-Allow-Origin", mobileOrigin);
    }

    @Test
    void rejectsOriginOutsideConfiguredList() {
        client.options().uri("/api/v1/checkin/verify").header("Origin", "https://other.example.test")
                .header("Access-Control-Request-Method", "POST")
                .exchange().expectStatus().isForbidden().expectHeader().doesNotExist("Access-Control-Allow-Origin");
    }

    @Test
    void returnsContractErrorWhenTouristIsUnauthenticated() {
        String path = "/api/v1/pois/sample";
        client.get().uri(path).exchange().expectStatus().isUnauthorized().expectBody()
                .jsonPath("$.success").isEqualTo(false)
                .jsonPath("$.error.code").isEqualTo("UNAUTHORIZED")
                .jsonPath("$.error.path").isEqualTo(path);
    }
}
