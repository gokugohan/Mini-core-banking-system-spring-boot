package com.banking.accountservice.config;

import com.banking.accountservice.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Security configuration for Account Service.
 *
 * Access rules:
 * - GET /accounts/{userId}  → any authenticated user (view balance)
 * - POST /accounts/{userId}/deposit → any authenticated user
 * - POST /accounts/{userId}/withdraw → any authenticated user (JWT required)
 * - POST /accounts/transfer → any authenticated user (JWT required)
 *
 * The API Gateway performs additional authorization checks (e.g., ensuring
 * users can only access their own accounts), so the Account Service trusts
 * valid JWT tokens from the gateway.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth
                // Allow account creation without auth (called internally when user registers)
                .requestMatchers(HttpMethod.POST, "/accounts/create").permitAll()
                // All financial operations require authentication
                .anyRequest().authenticated()
            )
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
