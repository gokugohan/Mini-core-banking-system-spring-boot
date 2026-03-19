package com.banking.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the API Gateway.
 *
 * The API Gateway is the single entry point for all client requests.
 * It runs on port 8080 and is built on Spring Cloud Gateway (WebFlux/reactive).
 *
 * Responsibilities:
 * 1. ROUTING: Forward requests to the correct microservice
 *    - /api/auth/**     → User Service (port 8081)
 *    - /api/users/**    → User Service (port 8081)
 *    - /api/accounts/** → Account Service (port 8082)
 *
 * 2. JWT AUTHENTICATION: Validate JWT tokens on protected endpoints
 *    (withdraw, transfer) before forwarding requests
 *
 * 3. RATE LIMITING: 5 requests/second per user/IP to prevent abuse
 *
 * 4. REQUEST LOGGING: Log all incoming requests with timing information
 *
 * Note: This uses Spring WebFlux (reactive), not Spring MVC.
 * All filters must be reactive (return Mono/Flux).
 */
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
