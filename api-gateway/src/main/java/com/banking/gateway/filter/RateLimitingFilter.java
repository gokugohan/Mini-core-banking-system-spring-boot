package com.banking.gateway.filter;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rate Limiting Filter using the Token Bucket algorithm (Bucket4j library).
 *
 * Token Bucket Algorithm:
 * - Each user gets a "bucket" with a fixed capacity (e.g., 5 tokens)
 * - Each request consumes 1 token
 * - Tokens are replenished at a fixed rate (e.g., 5 per second)
 * - If the bucket is empty, the request is rejected with 429 Too Many Requests
 *
 * Rate limits are applied per user (identified by JWT email) or per IP address
 * for unauthenticated requests.
 *
 * The buckets are stored in an in-memory ConcurrentHashMap.
 * For production, use Redis-backed buckets for distributed rate limiting
 * across multiple gateway instances.
 *
 * Filter order: runs after JWT filter (ORDER = 0)
 */
@Component
@Slf4j
public class RateLimitingFilter implements GlobalFilter, Ordered {

    @Value("${rate-limiting.requests-per-second:5}")
    private int requestsPerSecond;

    /**
     * In-memory store of rate limit buckets.
     * Key: user email (authenticated) or IP address (unauthenticated)
     * Value: Bucket4j token bucket instance
     *
     * ConcurrentHashMap ensures thread-safety for concurrent requests.
     */
    private final Map<String, Bucket> bucketCache = new ConcurrentHashMap<>();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // Identify the client: prefer JWT email, fall back to IP address
        String clientKey = getClientKey(exchange);

        Bucket bucket = bucketCache.computeIfAbsent(clientKey, this::createNewBucket);

        // Try to consume 1 token (non-blocking)
        if (bucket.tryConsume(1)) {
            // Token available - allow request through
            return chain.filter(exchange);
        } else {
            // Bucket empty - rate limit exceeded
            log.warn("Rate limit exceeded for client: {}", clientKey);
            return tooManyRequests(exchange);
        }
    }

    @Override
    public int getOrder() {
        return 0;  // Runs after JWT filter (order -1)
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Determine the rate limit key for this request.
     * Authenticated users are identified by email (more fair than IP for shared networks).
     * Unauthenticated requests are limited by IP address.
     */
    private String getClientKey(ServerWebExchange exchange) {
        // Check if JWT filter added user email header
        String userEmail = exchange.getRequest().getHeaders().getFirst("X-Auth-User-Email");
        if (userEmail != null) {
            return "user:" + userEmail;
        }

        // Fall back to remote IP address
        String remoteAddress = exchange.getRequest().getRemoteAddress() != null
                ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                : "unknown";
        return "ip:" + remoteAddress;
    }

    /**
     * Create a new token bucket for a client.
     * Bandwidth.classic creates a bucket that refills 'requestsPerSecond' tokens per second.
     *
     * @param key the client identifier (used for logging only)
     * @return new Bucket4j bucket instance
     */
    private Bucket createNewBucket(String key) {
        log.debug("Creating new rate limit bucket for: {}", key);
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(requestsPerSecond)                    // Max burst capacity
                        .refillGreedy(requestsPerSecond, Duration.ofSeconds(1))  // Refill rate
                        .build())
                .build();
    }

    /**
     * Return 429 Too Many Requests with helpful headers.
     * Includes Retry-After header so clients know when to retry.
     */
    private Mono<Void> tooManyRequests(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set("Retry-After", "1");  // Retry after 1 second
        response.getHeaders().set("X-RateLimit-Limit", String.valueOf(requestsPerSecond));

        String body = String.format(
                "{\"status\": 429, \"error\": \"Too Many Requests\", " +
                "\"message\": \"Rate limit exceeded. Maximum %d requests per second.\"}",
                requestsPerSecond);
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes());

        return response.writeWith(Mono.just(buffer));
    }
}
