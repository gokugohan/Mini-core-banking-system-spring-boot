package com.banking.gateway.filter;

import com.banking.gateway.config.JwtService;
import com.banking.gateway.model.JwtClaims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Global JWT Authentication Filter for Spring Cloud Gateway.
 *
 * This filter runs on EVERY request passing through the gateway.
 * It checks if the requested path requires authentication,
 * validates the JWT token if present, and either:
 * - Allows the request through (with user info forwarded as headers)
 * - Rejects with 401 Unauthorized
 *
 * Implementation note:
 * Spring Cloud Gateway is WebFlux-based (reactive). Filters must return
 * Mono<Void> instead of void. We use reactor's Mono.just() and
 * exchange.getResponse().setComplete() for async-safe operations.
 *
 * Filter order: runs first (ORDER = -1) before rate limiting
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private final JwtService jwtService;

    /**
     * Paths that require JWT authentication.
     * Add any sensitive endpoint patterns here.
     */
    private static final List<String> PROTECTED_PATHS = List.of(
            "/api/accounts/",            // All account operations
            "/api/users/"               // User management (except POST /api/users for registration)
    );

    /**
     * Paths explicitly excluded from authentication (public endpoints).
     * Note: /api/accounts/create is NOT listed here because it is called
     * directly by User Service (service-to-service, not via the gateway).
     * The gateway only sees client-facing traffic.
     */
    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/auth/login",           // Login - must be public
            "/api/users"                // POST /api/users - registration is public
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod().name();

        log.debug("Gateway request: {} {}", method, path);

        // Skip auth for explicitly public paths
        if (isPublicPath(path, method)) {
            return chain.filter(exchange);
        }

        // Check if this path requires authentication
        if (requiresAuthentication(path)) {
            String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

            // Reject if no Authorization header or not a Bearer token
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                log.warn("Missing JWT token for protected path: {}", path);
                return unauthorized(exchange, "Authentication required. Please provide a valid JWT token.");
            }

            String token = authHeader.substring(7);

            // Validate JWT
            if (!jwtService.isValid(token)) {
                log.warn("Invalid/expired JWT token for path: {}", path);
                return unauthorized(exchange, "Invalid or expired JWT token.");
            }

            // Extract claims and forward user info to downstream services as headers
            JwtClaims claims = jwtService.extractClaims(token);
            log.debug("Authenticated request: email={}, role={}", claims.getEmail(), claims.getRole());

            // Add user info headers so downstream services know who's making the request
            // Downstream services can trust these headers since they come from the gateway
            ServerHttpRequest mutatedRequest = request.mutate()
                    .header("X-Auth-User-Email", claims.getEmail())
                    .header("X-Auth-User-Role", claims.getRole() != null ? claims.getRole() : "CUSTOMER")
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        }

        return chain.filter(exchange);
    }

    /** Run this filter before all others (highest priority) */
    @Override
    public int getOrder() {
        return -1;
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private boolean requiresAuthentication(String path) {
        return PROTECTED_PATHS.stream().anyMatch(path::startsWith);
    }

    private boolean isPublicPath(String path, String method) {
        // POST /api/users is public (registration)
        if (path.equals("/api/users") && method.equals("POST")) return true;
        return PUBLIC_PATHS.stream().anyMatch(path::equals);
    }

    /**
     * Return a 401 Unauthorized response with a JSON body.
     * Using reactive response writing pattern (DataBuffer).
     */
    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String body = String.format(
                "{\"status\": 401, \"error\": \"Unauthorized\", \"message\": \"%s\"}", message);
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes());

        return response.writeWith(Mono.just(buffer));
    }
}
