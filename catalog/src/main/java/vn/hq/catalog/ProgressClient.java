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

    ProgressClient(@Value("${PROGRESS_URL}") String url) {
        var http = java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofMillis(1500));
        client = RestClient.builder().baseUrl(url + "/api/v1/progress").requestFactory(factory).build();
    }

    private JsonNode read(String path, String user) {
        try {
            var body = client.get().uri(path).header("X-User-Id", user).header("X-User-Role","TOURIST")
                    .retrieve().body(JsonNode.class);
            if (body != null && body.path("success").asBoolean(false) && body.hasNonNull("data"))
                return body.get("data");
        } catch (HttpClientErrorException.NotFound ex) {
            // No tour progress until the first check-in.
            if (path.startsWith("/tours/")) return null;
        } catch (RestClientException ex) {
            throw new Fault(503, "PROGRESS_UNAVAILABLE", "Chưa kết nối được dịch vụ tiến độ.");
        }
        throw invalid();
    }

    private Fault invalid() {
        return new Fault(502, "INVALID_PROGRESS", "Phản hồi tiến độ không hợp lệ.");
    }

    public Set<String> completed(String user, String tourId) {
        var data = read("/tours/" + tourId, user);
        if (data == null) return Set.of();
        if (!tourId.equals(data.path("tourId").asText()) || !data.path("quests").isArray()) throw invalid();
        Set<String> ids = new HashSet<>();
        for (var item : data.get("quests"))
            if ("COMPLETED".equals(item.path("status").asText())) ids.add(item.path("questId").asText());
        return ids;
    }

    public boolean unlocked(String user, String contentId) {
        var items = read("/unlocked-content", user);
        if (!items.isArray()) throw invalid();
        for (var item : items)
            if (contentId.equals(item.path("contentId").asText())) return true;
        return false;
    }
}
