package com.banking.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * Security configuration for the API Gateway.
 *
 * The gateway uses Spring WebFlux security (reactive), not the standard
 * Spring MVC security. Key difference: ServerHttpSecurity vs HttpSecurity.
 *
 * We disable Spring Security's built-in authentication at the gateway level
 * because our custom JwtAuthenticationFilter handles all authentication.
 * Spring Security is still active here to handle CORS and CSRF properly.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        http
            // Disable CSRF: stateless REST API with JWT doesn't need CSRF
            .csrf(ServerHttpSecurity.CsrfSpec::disable)

            // Allow all requests at the framework level
            // Our custom JwtAuthenticationFilter handles the actual auth decisions
            .authorizeExchange(exchanges -> exchanges.anyExchange().permitAll())

            // Disable form login and HTTP Basic (we use JWT)
            .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
            .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable);

        return http.build();
    }
}
