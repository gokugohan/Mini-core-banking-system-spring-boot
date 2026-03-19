package com.banking.userservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the User Service microservice.
 *
 * This service is responsible for:
 * - User registration and profile management (CRUD operations)
 * - Authentication (login) and JWT token issuance
 * - Role-based access control (CUSTOMER vs ADMIN)
 *
 * It runs on port 8081 and connects to the 'banking_users' PostgreSQL database.
 */
@SpringBootApplication
public class UserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
