package vn.hq.gateway;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import com.github.benmanes.caffeine.cache.*;
import org.springframework.cloud.gateway.filter.*;
import org.springframework.core.Ordered;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
class Identity implements GlobalFilter, Ordered {
    private final GatewayErrors errors;
    private final Cache<String,AtomicInteger> counts=Caffeine.newBuilder().maximumSize(10000)
            .expireAfterWrite(Duration.ofMinutes(1)).build();
    Identity(GatewayErrors errors) { this.errors=errors; }
    public int getOrder() { return -10; }
    public Mono<Void> filter(ServerWebExchange ex,GatewayFilterChain chain) {
        return ex.getPrincipal().cast(JwtAuthenticationToken.class).flatMap(auth->{
            String user=auth.getToken().getSubject();
            if (counts.get(user,k->new AtomicInteger()).incrementAndGet()>120)
                return errors.write(ex,429,"RATE_LIMITED","Vượt giới hạn yêu cầu trong một phút.");
            var request=ex.getRequest().mutate().headers(h->{
                h.remove("Authorization"); h.set("X-User-Id",user);
                h.set("X-User-Role",auth.getToken().getClaimAsString("role"));
            }).build();
            return chain.filter(ex.mutate().request(request).build());
        });
    }
}
