package vn.hq.checkin;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

@Component
class HttpPartners implements Partners, ProgressClient {
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String tour, poi, progress;

    HttpPartners(ObjectMapper mapper,@Value("${TOUR_URL}") String tour,@Value("${POI_URL}") String poi,
                 @Value("${PROGRESS_URL}") String progress) {
        this.mapper=mapper;
        this.tour=tour; this.poi=poi; this.progress=progress;
        var http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var factory=new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(3));
        client=RestClient.builder().requestFactory(factory).defaultHeader("Content-Type","application/json").build();
    }

    private JsonNode data(RestClient.RequestHeadersSpec<?> request) {
        try {
            var response=request.retrieve().toEntity(JsonNode.class);
            var status=response.getStatusCode();
            JsonNode envelope=response.getBody();
            if (!(status.equals(HttpStatus.OK) || status.equals(HttpStatus.CREATED)) ||
                    envelope==null || !envelope.path("success").isBoolean() ||
                    !envelope.path("success").booleanValue() || !envelope.path("data").isObject())
                throw new Fault(502,"INVALID_UPSTREAM","Phản hồi service không hợp lệ.");
            return envelope.get("data");
        } catch (RestClientResponseException e) {
            int status=e.getStatusCode().value();
            if (status==403 || status==404 || status==409 || status==422 || status==400) {
                try {
                    var error=mapper.readTree(e.getResponseBodyAsByteArray()).required("error");
                    throw new Fault(status,error.required("code").asText(),error.required("message").asText());
                } catch (Fault f) { throw f; }
                catch (Exception invalid) { throw new Fault(502,"INVALID_UPSTREAM","Service trả lỗi sai contract."); }
            }
            throw new Fault(503,"PARTNER_UNAVAILABLE","Service liên quan tạm thời chưa sẵn sàng.");
        } catch (RestClientException e) {
            throw new Fault(503,"PARTNER_UNAVAILABLE","Chưa kết nối được service liên quan.");
        }
    }
    private String text(JsonNode data,String field) {
        if (!data.path(field).isTextual() || data.path(field).asText().isBlank()) throw invalid();
        return data.get(field).textValue();
    }
    private Fault invalid() { return new Fault(502,"INVALID_UPSTREAM","Dữ liệu xác minh từ service không hợp lệ."); }
    public Quest quest(String user,Visit v) {
        var d=data(client.get().uri(tour+"/internal/v1/tours/{t}/quests/{q}/verify?userId={u}",v.tourId(),v.questId(),user));
        if (!d.path("isParticipant").isBoolean() || !d.path("isActive").isBoolean() ||
            !d.path("questOrder").isInt() || !d.path("expectedPoints").isInt()) throw invalid();
        return new Quest(text(d,"tourId"),text(d,"questId"),text(d,"userId"),text(d,"poiId"),
                d.get("isParticipant").booleanValue(),d.get("isActive").booleanValue(),
                d.get("questOrder").intValue(),d.get("expectedPoints").intValue());
    }
    public Poi poi(String id) {
        var d=data(client.get().uri(poi+"/internal/v1/pois/{id}/geofence",id));
        if (!id.equals(text(d,"poiId")) || !d.path("latitude").isNumber() || !d.path("longitude").isNumber()
                || !d.path("geofenceRadius").isNumber()) throw invalid();
        var p=new Poi(id,text(d,"name"),d.get("latitude").asDouble(),d.get("longitude").asDouble(),
                d.get("geofenceRadius").asDouble(),text(d,"status"));
        if (!(Math.abs(p.latitude())<=90 && Math.abs(p.longitude())<=180 && p.geofenceRadius()>0
                && Double.isFinite(p.geofenceRadius()))) throw invalid();
        return p;
    }
    public void send(Map<String,Object> event) {
        byte[] payload;
        try { payload=mapper.writeValueAsBytes(event); }
        catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
        var receipt=data(client.post().uri(progress+"/internal/v1/progress/check-in")
                .header("Idempotency-Key",event.get("checkInId").toString()).contentLength(payload.length).body(payload));
        if (!"COMPLETED".equals(receipt.path("questStatus").asText()))
            throw new Fault(502,"INVALID_UPSTREAM","Progress chưa xác nhận nhiệm vụ đã hoàn thành.");
    }
}
