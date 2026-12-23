package com.ecochallenge.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limitation en mémoire des tentatives sur les endpoints d'authentification sensibles.
 * Par instance JVM : en production, remplacer par un store distribué (Redis) si multi-instances.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private static final Set<String> PROTECTED_PATHS = Set.of(
            "/api/auth/login", "/api/v1/auth/login",
            "/api/auth/refresh", "/api/v1/auth/refresh",
            "/api/auth/forgot-password", "/api/v1/auth/forgot-password",
            "/api/auth/reset-password", "/api/v1/auth/reset-password",
            "/api/v1/public/contact");

    private final Map<String, List<Long>> hits = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final long windowSeconds;

    public RateLimitFilter(@Value("${app.security.rate-limit.max-attempts:10}") int maxAttempts,
                           @Value("${app.security.rate-limit.window-seconds:60}") long windowSeconds) {
        this.maxAttempts = maxAttempts;
        this.windowSeconds = windowSeconds;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getAttribute("rateLimitChecked") != null) {
            chain.doFilter(request, response);
            return;
        }
        request.setAttribute("rateLimitChecked", Boolean.TRUE);
        String path = request.getRequestURI();
        if ("POST".equalsIgnoreCase(request.getMethod()) && PROTECTED_PATHS.contains(path)) {
            String key = clientIp(request) + ":" + path;
            long now = Instant.now().getEpochSecond();
            List<Long> timestamps = hits.computeIfAbsent(key, k -> new ArrayList<>());
            synchronized (timestamps) {
                timestamps.removeIf(t -> now - t >= windowSeconds);
                if (timestamps.size() >= maxAttempts) {
                    response.setStatus(429);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write(String.format(
                            "{\"timestamp\":\"%s\",\"status\":429,\"error\":\"Too Many Requests\"," +
                            "\"message\":\"Too many attempts\",\"path\":\"%s\"}",
                            Instant.now(), path.replace("\"", "'")));
                    return;
                }
                timestamps.add(now);
            }
        }
        chain.doFilter(request, response);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }
}
