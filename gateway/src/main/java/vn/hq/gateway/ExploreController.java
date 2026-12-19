package vn.hq.gateway;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

@RestController
class ExploreController {
    record Place(String poiId, String name, String description, double latitude, double longitude, String imageUrl) {}
    record Stop(String tourId, String name, String poiId) {}
    record Places(List<Place> data) {}
    record Stops(List<Stop> data) {}
    record Tour(String tourId, String name, List<String> stops) {}
    record Catalog(List<Place> places, List<Tour> tours, boolean toursAvailable) {}

    private final WebClient poi;
    private final WebClient tour;

    ExploreController(@Value("${POI_URL}") String poiUrl, @Value("${TOUR_URL}") String tourUrl) {
        var http = GatewayApplication.serviceDns().customize(HttpClient.create());
        var builder = WebClient.builder().clientConnector(new ReactorClientHttpConnector(http))
                .codecs(c -> c.defaultCodecs().maxInMemorySize(4 * 1024 * 1024));
        poi = builder.baseUrl(poiUrl).build();
        tour = builder.baseUrl(tourUrl).build();
    }

    @GetMapping("/api/v1/explore")
    Mono<Map<String,Object>> explore(ServerHttpResponse response) {
        response.getHeaders().setCacheControl(CacheControl.noStore());
        var places = poi.get().uri("/internal/v1/explore/places").retrieve().bodyToMono(Places.class)
                .map(Places::data).switchIfEmpty(Mono.error(new IllegalStateException("Missing places")))
                .timeout(Duration.ofSeconds(8));
        var stops = tour.get().uri("/internal/v1/explore/tours").retrieve().bodyToMono(Stops.class)
                .map(Stops::data).timeout(Duration.ofSeconds(5)).map(Optional::of)
                .defaultIfEmpty(Optional.empty()).onErrorReturn(Optional.empty());
        return Mono.zip(places, stops, ExploreController::catalog)
                .map(data -> Map.of("success", true, "data", data, "timestamp", Instant.now(),
                        "message", "Danh sách địa điểm và hành trình"));
    }

    // Don't advertise a route that would strand visitors at a hidden or closed stop.
    static Catalog catalog(List<Place> places, Optional<List<Stop>> stops) {
        var visible = places.stream().map(Place::poiId).collect(Collectors.toSet());
        var groups = stops.orElseGet(List::of).stream().collect(
                Collectors.groupingBy(Stop::tourId, LinkedHashMap::new, Collectors.toList()));
        var routes = groups.values().stream()
                .filter(group -> group.stream().allMatch(s -> visible.contains(s.poiId())))
                .map(group -> new Tour(group.getFirst().tourId(), group.getFirst().name(),
                        group.stream().map(Stop::poiId).toList())).toList();
        return new Catalog(places, routes, stops.isPresent());
    }
}
