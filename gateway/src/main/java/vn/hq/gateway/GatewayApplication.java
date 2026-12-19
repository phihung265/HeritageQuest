package vn.hq.gateway;

import java.time.Duration;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.cloud.gateway.route.*;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) { SpringApplication.run(GatewayApplication.class,args); }

    @Bean static HttpClientCustomizer serviceDns() {
        // A Compose service can move to another IP while the gateway stays up.
        return client -> client.resolver(dns -> dns.cacheMaxTimeToLive(Duration.ofSeconds(2))
                .cacheNegativeTimeToLive(Duration.ZERO));
    }

    @Bean RouteLocator routes(RouteLocatorBuilder builder, Environment env) {
        var routes=builder.routes();
        routes.route("auth", r -> r.path("/api/v1/auth/**")
                .uri(env.getProperty("AUTH_URL", "http://auth:8086")));
        for (String scope : new String[]{"pois","tours","quests","checkin","progress","rewards"}) {
            String key=switch(scope) {
                case "pois" -> "POI";
                case "tours","quests" -> "TOUR";
                case "rewards" -> "REWARD";
                default -> scope.toUpperCase(java.util.Locale.ROOT);
            };
            routes.route(scope,r->r.path("/api/v1/"+scope,"/api/v1/"+scope+"/**").uri(env.getRequiredProperty(key+"_URL")));
        }
        return routes.build();
    }
}
