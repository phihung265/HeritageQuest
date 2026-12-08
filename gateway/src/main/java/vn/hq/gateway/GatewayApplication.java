package vn.hq.gateway;

import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.route.*;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) { SpringApplication.run(GatewayApplication.class,args); }

    @Bean RouteLocator routes(RouteLocatorBuilder builder, Environment env) {
        var routes=builder.routes();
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
