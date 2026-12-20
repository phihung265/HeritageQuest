package vn.hq.gateway;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import org.springframework.security.config.web.server.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.cors.*;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import reactor.core.publisher.Mono;

@Configuration
class Security {
    @Bean ReactiveJwtDecoder decoder(@Value("${JWT_SECRET}") String secret) {
        byte[] bytes=secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length<32) throw new IllegalArgumentException("JWT_SECRET requires 32 bytes");
        var decoder=NimbusReactiveJwtDecoder.withSecretKey(new SecretKeySpec(bytes,"HmacSHA256")).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer("heritagequest"),
                jwt-> jwt.getExpiresAt()!=null && jwt.getAudience()!=null && jwt.getAudience().contains("heritagequest-api")
                        && jwt.getSubject()!=null && jwt.getSubject().matches("[A-Za-z0-9_-]{1,128}")
                        && List.of("TOURIST","ORGANIZER","ADMIN").contains(String.valueOf(jwt.getClaims().get("role")))
                        ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"))));
        return decoder;
    }

    @Bean SecurityWebFilterChain chain(ServerHttpSecurity http,GatewayErrors errors,
                                       @Value("${UI_ORIGIN:http://localhost:5173}") String origin) {
        var cors=new CorsConfiguration();
        cors.setAllowedOrigins(Arrays.stream(origin.split(",")).map(String::strip).filter(value -> !value.isEmpty()).toList());
        cors.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization","Content-Type","Idempotency-Key","X-HQ-Auth","X-HQ-Session"));
        var source=new UrlBasedCorsConfigurationSource(); source.registerCorsConfiguration("/api/v1/**",cors);
        var denied=(org.springframework.security.web.server.authorization.ServerAccessDeniedHandler)
                (ex,e)->errors.write(ex,403,"FORBIDDEN","Vai trò không có quyền thực hiện thao tác.");
        var unauthorized=(org.springframework.security.web.server.ServerAuthenticationEntryPoint)
                (ex,e)->errors.write(ex,401,"UNAUTHORIZED","Cần JWT hợp lệ.");
        var authPost = ServerWebExchangeMatchers.pathMatchers(HttpMethod.POST,"/api/v1/auth/**");
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(c->c.configurationSource(source))
                .addFilterBefore((ex,chain) -> authPost.matches(ex).flatMap(match -> {
                    if (match.isMatch() && !"1".equals(ex.getRequest().getHeaders().getFirst("X-HQ-Auth")))
                        return errors.write(ex,403,"INVALID_CLIENT","Yêu cầu xác thực không hợp lệ.");
                    return chain.filter(ex);
                }),SecurityWebFiltersOrder.AUTHORIZATION)
                .authorizeExchange(a->a
                        .pathMatchers(HttpMethod.GET,"/actuator/health","/api/v1/explore").permitAll()
                        .matchers(authPost).permitAll()
                        .pathMatchers("/api/v1/auth/**").denyAll()
                        .pathMatchers(HttpMethod.POST,"/api/v1/checkin/verify").hasAnyRole("TOURIST","ADMIN")
                        .pathMatchers("/api/v1/rewards/admin/**").hasRole("ADMIN")
                        .pathMatchers("/api/v1/tours/admin/**").hasAnyRole("ORGANIZER","ADMIN")
                        .pathMatchers(HttpMethod.GET,"/api/v1/**").authenticated()
                        .pathMatchers(HttpMethod.POST,"/api/v1/tours/*/join").authenticated()
                        .pathMatchers("/api/v1/pois/**","/api/v1/tours/**","/api/v1/quests/**").hasAnyRole("ORGANIZER","ADMIN")
                        .anyExchange().denyAll())
                .exceptionHandling(e->e.authenticationEntryPoint(unauthorized).accessDeniedHandler(denied))
                .oauth2ResourceServer(o->o.authenticationEntryPoint(unauthorized).accessDeniedHandler(denied)
                        .jwt(j->j.jwtAuthenticationConverter(jwt->Mono.just(new JwtAuthenticationToken(jwt,
                          List.of(new SimpleGrantedAuthority("ROLE_"+jwt.getClaimAsString("role"))))))))
                .build();
    }
}
