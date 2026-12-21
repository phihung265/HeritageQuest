package vn.hq.poi;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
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

    private JsonNode read(String user) {
        for (int attempt = 1; ; attempt++) {
            try {
                var body = client.get().uri("/unlocked-content").header("X-User-Id", user).header("X-User-Role","TOURIST")
                        .retrieve().body(JsonNode.class);
                if (body == null || !body.path("success").isBoolean() || !body.path("success").booleanValue()
                        || !body.hasNonNull("data")) throw invalid();
                return body.get("data");
            } catch (RestClientException ex) {
                int status = ex instanceof RestClientResponseException response ? response.getStatusCode().value() : 0;
                if (!(ex instanceof ResourceAccessException) && status != 408 && status != 500
                        && status != 502 && status != 503 && status != 504) throw invalid();
                if (attempt == 2) break;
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

    public boolean unlocked(String user, String contentId) {
        var items = read(user);
        if (!items.isArray()) throw invalid();
        for (var item : items)
            if (contentId.equals(item.path("contentId").asText())) return true;
        return false;
    }
}
