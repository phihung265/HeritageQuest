package vn.hq.gateway;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import java.util.concurrent.atomic.AtomicInteger;
import com.github.benmanes.caffeine.cache.*;
import org.springframework.cloud.gateway.filter.*;
import vn.hq.gateway.auth.SessionVerifier;
import org.springframework.core.Ordered;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
class Identity implements GlobalFilter, Ordered {
    @Value("${hq.require-session:false}")
    private boolean requireSession;
    private final GatewayErrors errors;
    private final SessionVerifier sessions;
    private final Cache<String,AtomicInteger> counts=Caffeine.newBuilder().maximumSize(10000)
            .expireAfterWrite(Duration.ofMinutes(1)).build();
    Identity(GatewayErrors errors, SessionVerifier sessions) {
        this.errors=errors;
        this.sessions=sessions;
    }
    public int getOrder() { return -10; }
    public Mono<Void> filter(ServerWebExchange ex,GatewayFilterChain chain) {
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
            if (sid==null) return requireSession
                    ? errors.write(ex,401,"SESSION_REQUIRED","Cần đăng nhập để sử dụng dịch vụ.")
                    : chain.filter(verified);
            return sessions.active(sid,user,auth.getToken().getClaimAsString("role"))
                    .map(ok->ok?200:401)
                    .timeout(Duration.ofSeconds(2)).defaultIfEmpty(503).onErrorReturn(503)
                    .flatMap(status->switch(status) {
                        case 200 -> chain.filter(verified);
                        case 401 -> errors.write(ex,401,"SESSION_ENDED","Phiên đăng nhập đã kết thúc.");
                        default -> errors.write(ex,503,"AUTH_UNAVAILABLE","Chưa kiểm tra được phiên đăng nhập.");
                    });
        });
    }
}
