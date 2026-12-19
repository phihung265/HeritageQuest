package vn.hq.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

@Component
public class ProgressClient {
    private final RestClient client;
    private final RestClient verificationClient;

    ProgressClient(@Value("${PROGRESS_URL}") String url) {
        var http = java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
        client = progressClient(http, url, 1500);
        // One read inside Check-in's 3s deadline. Leave room for Tour's SQL queries and response.
        verificationClient = progressClient(http, url, 2600);
    }

    private static RestClient progressClient(java.net.http.HttpClient http, String url, int timeoutMs) {
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));
        return RestClient.builder().baseUrl(url + "/api/v1/progress").requestFactory(factory).build();
    }

    private JsonNode read(String path, String user, boolean retry) {
        var reader = retry ? client : verificationClient;
        for (int attempt = 1; ; attempt++) {
            try {
                var body = reader.get().uri(path).header("X-User-Id", user).header("X-User-Role","TOURIST")
                        .retrieve().body(JsonNode.class);
                if (body == null || !body.path("success").isBoolean() || !body.path("success").booleanValue()
                        || !body.hasNonNull("data")) throw invalid();
                return body.get("data");
            } catch (HttpClientErrorException.NotFound ex) {
                // A missing route or an HTML 404 must not reset the user's progress.
                if (path.startsWith("/tours/")) {
                    try {
                        JsonNode body = ex.getResponseBodyAs(JsonNode.class);
                        if (body != null && body.path("success").isBoolean() && !body.path("success").booleanValue()
                                && "NOT_FOUND".equals(body.path("error").path("code").asText())) return null;
                    } catch (RestClientException ignored) {
                        throw invalid();
                    }
                }
                throw invalid();
            } catch (RestClientException ex) {
                int status = ex instanceof RestClientResponseException response ? response.getStatusCode().value() : 0;
                if (!(ex instanceof ResourceAccessException) && status != 408 && status != 500
                        && status != 502 && status != 503 && status != 504) throw invalid();
                if (!retry || attempt == 2) break;
                try {
                    Thread.sleep(200);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        throw new Fault(503, "PROGRESS_UNAVAILABLE", "Chưa kết nối được dịch vụ tiến độ.");
    }

    private Fault invalid() {
        return new Fault(502, "INVALID_PROGRESS", "Phản hồi tiến độ không hợp lệ.");
    }

    public Set<String> completed(String user, String tourId) {
        return completed(user, tourId, true);
    }

    // Check-in itself has a three-second timeout for the entire verification.
    public Set<String> completedForVerification(String user, String tourId) {
        return completed(user, tourId, false);
    }

    private Set<String> completed(String user, String tourId, boolean retry) {
        var data = read("/tours/" + tourId, user, retry);
        if (data == null) return Set.of();
        if (!tourId.equals(data.path("tourId").asText()) || !data.path("quests").isArray()) throw invalid();
        Set<String> ids = new HashSet<>();
        for (var item : data.get("quests"))
            if ("COMPLETED".equals(item.path("status").asText())) ids.add(item.path("questId").asText());
        return ids;
    }

    public boolean unlocked(String user, String contentId) {
        var items = read("/unlocked-content", user, true);
        if (!items.isArray()) throw invalid();
        for (var item : items)
            if (contentId.equals(item.path("contentId").asText())) return true;
        return false;
    }
}
