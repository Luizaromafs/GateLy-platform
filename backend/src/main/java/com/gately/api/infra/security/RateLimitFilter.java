package com.gately.api.infra.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gately.api.config.RateLimitProperties;
import com.gately.api.web.advice.ApiErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Filtro de rate limiting em janela fixa por IP + grupo de endpoint.
 * Instanciado diretamente na SecurityFilterChain (sem @Component) para evitar
 * registro duplicado no container Servlet.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_IP_LENGTH = 64;
    private static final int TOO_MANY_REQUESTS = HttpStatus.TOO_MANY_REQUESTS.value();

    private final RateLimitProperties properties;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();
    private final AtomicInteger cleanupGuard = new AtomicInteger();

    public RateLimitFilter(RateLimitProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        if (!properties.enabled() || !HttpMethod.POST.matches(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        Rule rule = resolveRule(request.getRequestURI());
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        long nowMillis = System.currentTimeMillis();
        maybeEvictExpired(nowMillis);

        String key = rule.bucket() + ":" + resolveClientIp(request);
        WindowCounter counter = counters.computeIfAbsent(
                key,
                ignored -> new WindowCounter(nowMillis + rule.windowMillis())
        );

        long retryAfterSeconds = counter.tryAcquire(nowMillis, rule.maxRequests(), rule.windowMillis());
        if (retryAfterSeconds > 0) {
            response.setStatus(TOO_MANY_REQUESTS);
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            ApiErrorResponse error = ApiErrorResponse.of(
                    TOO_MANY_REQUESTS,
                    HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                    "Muitas requisições em sequência. Aguarde alguns segundos e tente novamente.",
                    request.getRequestURI(),
                    List.of("retryAfterSeconds: " + retryAfterSeconds)
            );
            objectMapper.writeValue(response.getWriter(), error);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private Rule resolveRule(String uri) {
        if (uri == null) {
            return null;
        }
        return switch (uri) {
            case "/api/auth/login", "/api/auth/register", "/api/auth/change-password" ->
                    new Rule("auth", properties.authMaxRequests(), properties.authWindowSeconds() * 1000L);
            case "/api/check-in" ->
                    new Rule("checkin", properties.checkInMaxRequests(), properties.checkInWindowSeconds() * 1000L);
            default -> null;
        };
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (properties.trustProxyHeaders()) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                int commaIdx = forwarded.indexOf(',');
                String first = (commaIdx >= 0 ? forwarded.substring(0, commaIdx) : forwarded).trim();
                if (!first.isEmpty() && first.length() <= MAX_IP_LENGTH) {
                    return first;
                }
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr;
    }

    private void maybeEvictExpired(long nowMillis) {
        if (counters.size() < properties.maxTrackedClients()) {
            return;
        }
        if (cleanupGuard.compareAndSet(0, 1)) {
            try {
                counters.entrySet().removeIf(entry -> entry.getValue().isExpired(nowMillis));
                if (counters.size() >= properties.maxTrackedClients()) {
                    counters.clear();
                }
            } finally {
                cleanupGuard.set(0);
            }
        }
    }

    private record Rule(String bucket, int maxRequests, long windowMillis) {
    }

    private static final class WindowCounter {
        private long resetAtMillis;
        private int count;

        private WindowCounter(long resetAtMillis) {
            this.resetAtMillis = resetAtMillis;
            this.count = 0;
        }

        private synchronized long tryAcquire(long nowMillis, int maxRequests, long windowMillis) {
            if (nowMillis >= resetAtMillis) {
                resetAtMillis = nowMillis + windowMillis;
                count = 1;
                return 0L;
            }
            if (count >= maxRequests) {
                long remainingMillis = resetAtMillis - nowMillis;
                return Math.max(1L, (remainingMillis + 999L) / 1000L);
            }
            count++;
            return 0L;
        }

        private synchronized boolean isExpired(long nowMillis) {
            return nowMillis >= resetAtMillis;
        }
    }
}
