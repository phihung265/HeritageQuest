package vn.hq.gateway;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import com.github.benmanes.caffeine.cache.*;
import org.springframework.cloud.gateway.filter.*;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import reactor.netty.http.client.HttpClient;
import org.springframework.core.Ordered;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
class Identity implements GlobalFilter, Ordered {
    private final GatewayErrors errors;
    private final WebClient sessions;
    private final Cache<String,AtomicInteger> counts=Caffeine.newBuilder().maximumSize(10000)
            .expireAfterWrite(Duration.ofMinutes(1)).build();
    Identity(GatewayErrors errors, @Value("${AUTH_URL:http://auth:8086}") String url) {
        this.errors=errors;
        var http=GatewayApplication.serviceDns().customize(HttpClient.create());
        sessions=WebClient.builder().baseUrl(url).clientConnector(new ReactorClientHttpConnector(http)).build();
    }
    public int getOrder() { return -10; }
    public Mono<Void> filter(ServerWebExchange ex,GatewayFilterChain chain) {
        Route route=ex.getRequiredAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        if ("auth".equals(route.getId())) {
            if (!"1".equals(ex.getRequest().getHeaders().getFirst("X-HQ-Auth")))
                return errors.write(ex,403,"INVALID_CLIENT","Yêu cầu xác thực không hợp lệ.");
            var request=ex.getRequest().mutate().headers(h->{
                h.remove("X-User-Id"); h.remove("X-User-Role"); h.remove("Authorization");
            }).build();
            return chain.filter(ex.mutate().request(request).build());
        }
        return ex.getPrincipal().cast(JwtAuthenticationToken.class).flatMap(auth->{
            String user=auth.getToken().getSubject();
            if (counts.get(user,k->new AtomicInteger()).incrementAndGet()>120)
                return errors.write(ex,429,"RATE_LIMITED","Vượt giới hạn yêu cầu trong một phút.");
            var request=ex.getRequest().mutate().headers(h->{
                h.remove("Authorization"); h.remove("Cookie"); h.set("X-User-Id",user);
                h.set("X-User-Role",auth.getToken().getClaimAsString("role"));
            }).build();
            var verified=ex.mutate().request(request).build();
            String sid=auth.getToken().getClaimAsString("sid");
            // Operator-issued API tokens predate browser sessions.
            if (sid==null) return chain.filter(verified);
            return sessions.get().uri("/internal/sessions/{sid}?user={user}&role={role}",
                            sid,user,auth.getToken().getClaimAsString("role"))
                    .retrieve().bodyToMono(Boolean.class).map(ok->ok?200:401)
                    .timeout(Duration.ofSeconds(2)).defaultIfEmpty(503).onErrorReturn(503)
                    .flatMap(status->switch(status) {
                        case 200 -> chain.filter(verified);
                        case 401 -> errors.write(ex,401,"SESSION_ENDED","Phiên đăng nhập đã kết thúc.");
                        default -> errors.write(ex,503,"AUTH_UNAVAILABLE","Chưa kết nối được dịch vụ tài khoản.");
                    });
        });
    }
}
