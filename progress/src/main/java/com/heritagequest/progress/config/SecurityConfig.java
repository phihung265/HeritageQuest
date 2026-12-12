package com.heritagequest.progress.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security: mở toàn bộ endpoint (permitAll).
 *
 * <p>Lý do: Gateway là tầng duy nhất verify JWT (contract v1.0 mục 2).
 * Service này chỉ tin header {@code X-User-Id}/{@code X-User-Role} mà Gateway
 * đã inject — xem {@link GatewayHeadersFilter}. Khi chạy local không qua
 * Gateway, client tự gửi 2 header đó (giống giao diện Tourist demo).
 *
 * <p>API nội bộ ({@code /internal/v1/...}) được Gateway chặn từ Internet;
 * trong mạng nội bộ Docker, chỉ các service mới gọi được tới.
 */
@Configuration
public class SecurityConfig {

    private final GatewayHeadersFilter gatewayHeadersFilter;

    public SecurityConfig(GatewayHeadersFilter gatewayHeadersFilter) {
        this.gatewayHeadersFilter = gatewayHeadersFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .addFilterBefore(gatewayHeadersFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
