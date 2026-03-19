package com.banking.userservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * HTTP client configuration.
 *
 * RestTemplate is used by UserService to call the Account Service
 * after successfully creating a user (to auto-create their account).
 *
 * In a production system you might prefer WebClient (reactive) or
 * OpenFeign (declarative), but RestTemplate is simpler for demonstration.
 */
@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
