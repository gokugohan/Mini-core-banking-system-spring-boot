package com.banking.accountservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the Account Service microservice.
 *
 * This service is responsible for:
 * - Managing account balances (one account per user)
 * - Processing deposits and withdrawals
 * - Handling money transfers between accounts
 * - Maintaining a complete transaction history (audit log)
 *
 * It runs on port 8082 and connects to the 'banking_accounts' PostgreSQL database.
 * JWT tokens issued by User Service are validated here for protected operations.
 */
@SpringBootApplication
public class AccountServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccountServiceApplication.class, args);
    }
}
