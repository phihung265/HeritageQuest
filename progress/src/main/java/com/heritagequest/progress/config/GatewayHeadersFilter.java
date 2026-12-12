package com.heritagequest.progress.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Đọc {@code X-User-Id} / {@code X-User-Role} mà Gateway inject (contract v1.0 mục 2)
 * và đưa vào {@link UserContext} cho controller/service dùng.
 * Không làm auth ở đây — Gateway đã verify JWT trước khi forward.
 */
@Component
public class GatewayHeadersFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String userId = request.getHeader("X-User-Id");
            String role = request.getHeader("X-User-Role");
            if (userId != null && !userId.isBlank()) {
                UserContext.set(userId.trim(), role == null ? null : role.trim());
            }
            filterChain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }
}
