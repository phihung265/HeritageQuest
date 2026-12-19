package vn.hq.catalog.tour;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import vn.hq.catalog.Fault;

/** Only the read and the revisioned PUT are safe to replay, never the public POST. */
@Component
@Profile("tour")
final class PublicationClient {
    private static final Logger log = LoggerFactory.getLogger(PublicationClient.class);
    private static final Duration BACKOFF = Duration.ofMillis(200);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final String poiUrl, progressUrl;
    private final Duration attemptLimit, budget;

    @Autowired
    PublicationClient(@Value("${POI_URL}") String poiUrl, @Value("${PROGRESS_URL}") String progressUrl) {
        // The gateway waits 12s. Share 10s across both dependencies, including retries.
        this(poiUrl, progressUrl, Duration.ofSeconds(4), Duration.ofSeconds(10));
    }

    PublicationClient(String poiUrl, String progressUrl, Duration attemptLimit, Duration budget) {
        this.poiUrl = poiUrl;
        this.progressUrl = progressUrl;
        this.attemptLimit = attemptLimit;
        this.budget = budget;
    }

    record Stage(String questId, String contentId) {}

    Publication start(String id, int revision) {
        return new Publication(id, revision);
    }

    final class Publication {
        private final String id;
        private final int revision;
        private final long deadline = System.nanoTime() + budget.toNanos();

        Publication(String id, int revision) {
            this.id = id;
            this.revision = revision;
        }

        JsonNode points(String user) {
            JsonNode data = call("POI", client -> client.get().uri(poiUrl + "/api/v1/pois")
                    .header("X-User-Id", user).header("X-User-Role", "TOURIST")
                    .retrieve().body(JsonNode.class));
            if (!data.isArray()) throw invalid("POI", "expected array");
            return data;
        }

        void define(List<Stage> stages) {
            var payload = Map.of("revision", revision, "stages", stages);
            JsonNode data = call("Progress", client -> client.put()
                    .uri(progressUrl + "/internal/v1/progress/tours/{id}/definition", id)
                    .body(payload).retrieve().body(JsonNode.class));
            if (!id.equals(data.path("tourId").textValue()) || !data.path("revision").isInt()
                    || data.path("revision").intValue() != revision || !data.path("totalQuests").isInt()
                    || data.path("totalQuests").intValue() != stages.size()) {
                throw invalid("Progress", "definition mismatch");
            }
        }

        private JsonNode call(String service, Function<RestClient, JsonNode> request) {
            for (int attempt = 1; attempt <= 2; attempt++) {
                long start = System.nanoTime();
                long remaining = deadline - start;
                if (remaining < TimeUnit.MILLISECONDS.toNanos(100)) break;
                var factory = new JdkClientHttpRequestFactory(http);
                factory.setReadTimeout(Duration.ofNanos(Math.min(remaining, attemptLimit.toNanos())));
                try {
                    JsonNode body = request.apply(RestClient.builder().requestFactory(factory).build());
                    if (body == null || !body.path("success").isBoolean() || !body.path("success").booleanValue()
                            || !body.hasNonNull("data")) {
                        throw invalid(service, "invalid envelope");
                    }
                    return body.get("data");
                } catch (RestClientException ex) {
                    int status = ex instanceof RestClientResponseException response ? response.getStatusCode().value() : 0;
                    log.warn("Publish tour={} revision={} service={} attempt={} durationMs={} status={} cause={}",
                            id, revision, service, attempt, TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start),
                            status, ex.getMostSpecificCause().getClass().getSimpleName());
                    if (status == 409 && service.equals("Progress")) {
                        throw new Fault(409, "PUBLICATION_CONFLICT", "Cấu hình hành trình đã thay đổi. Hãy tải lại.");
                    }
                    if (!(ex instanceof ResourceAccessException) && status != 408 && status != 502
                            && status != 503 && status != 504 && status != 500) {
                        throw invalid(service, "unexpected response");
                    }
                }
                if (attempt == 2 || deadline - System.nanoTime() <= BACKOFF.toNanos()) break;
                try {
                    Thread.sleep(BACKOFF);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            log.warn("Publish pending tour={} revision={} service={}", id, revision, service);
            throw new Fault(503, "PUBLICATION_PENDING", "Chưa đồng bộ được " + service
                    + ". Bản nháp vẫn được giữ. Hãy thử xuất bản lại.");
        }

        private Fault invalid(String service, String reason) {
            log.warn("Publish rejected tour={} revision={} service={} reason={}", id, revision, service, reason);
            return new Fault(502, "INVALID_PUBLICATION_RESPONSE",
                    "Phản hồi từ " + service + " không hợp lệ. Bản nháp vẫn được giữ.");
        }
    }
}
