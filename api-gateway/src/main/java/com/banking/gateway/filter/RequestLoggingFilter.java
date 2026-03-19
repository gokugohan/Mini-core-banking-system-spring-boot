package com.banking.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Request Logging Filter - logs all requests and response times.
 *
 * Runs last in the filter chain (ORDER = 1) to capture the full request lifecycle.
 * Uses reactor's doOnSuccess/doFinally for async-safe response status capture.
 *
 * Log format:
 * → REQUEST: [METHOD] /path [requestId]
 * ← RESPONSE: [METHOD] /path → [status] in Xms [requestId]
 */
@Component
@Slf4j
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String requestId = exchange.getRequest().getId();
        String method = request.getMethod().name();
        String path = request.getURI().getPath();
        long startTime = System.currentTimeMillis();

        // Log the incoming request
        log.info("→ REQUEST: {} {} [{}]", method, path, requestId);

        return chain.filter(exchange)
                .doFinally(signalType -> {
                    // Log after request completes (success or error)
                    long duration = System.currentTimeMillis() - startTime;
                    int statusCode = exchange.getResponse().getStatusCode() != null
                            ? exchange.getResponse().getStatusCode().value()
                            : 0;

                    log.info("← RESPONSE: {} {} → {} in {}ms [{}]",
                            method, path, statusCode, duration, requestId);
                });
    }

    @Override
    public int getOrder() {
        return 1;  // Runs after JWT (order -1) and rate limit (order 0)
    }
}
