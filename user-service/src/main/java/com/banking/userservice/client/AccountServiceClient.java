package com.banking.userservice.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * HTTP client for communicating with the Account Service.
 *
 * ─── WHY THIS EXISTS ───────────────────────────────────────────────────────
 * The User Service and Account Service have separate databases. When a new
 * user is registered, the Account Service has NO knowledge of that user.
 *
 * Without this client:
 *   1. POST /api/users → user row inserted in banking_users ✓
 *   2. POST /api/accounts/1/deposit → Account Service: "Account not found!" ✗
 *
 * With this client (synchronous auto-provisioning pattern):
 *   1. POST /api/users → user row inserted in banking_users ✓
 *   2. User Service immediately calls Account Service to create account ✓
 *   3. POST /api/accounts/1/deposit → Account Service: "Found account, done." ✓
 *
 * ─── COMMUNICATION FLOW ───────────────────────────────────────────────────
 *
 *   Client
 *     │  POST /api/users
 *     ▼
 *   API Gateway
 *     │  POST /users  (stripped /api)
 *     ▼
 *   User Service ──────────────────────────────────┐
 *     │  1. Insert user into banking_users DB       │ Synchronous REST call
 *     │  2. Call Account Service to create account  │ (internal, not via gateway)
 *     │                                             ▼
 *     │                                    Account Service
 *     │                                      INSERT INTO accounts
 *     │                                      (user_id=newUserId, balance=0)
 *     ▼
 *   Return UserResponse to client  ◄──────────────────────────────────────────
 *
 * ─── FAILURE HANDLING ─────────────────────────────────────────────────────
 * If the Account Service is down when a user registers, we LOG the error
 * but still return a success response. The user record is created; the
 * account can be created later via POST /api/accounts/create?userId={id}.
 *
 * In a production system you would use:
 * - Retries with exponential backoff (Spring Retry / Resilience4j)
 * - Outbox pattern: write a "pending account creation" record in the same
 *   transaction as the user, then a background job retries until success.
 * - Or replace this entire pattern with async events (Kafka/RabbitMQ).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AccountServiceClient {

    private final RestTemplate restTemplate;

    /**
     * Base URL of the Account Service.
     * Overridden in Docker via environment variable / application.yml.
     */
    @Value("${services.account-service.url:http://localhost:8082}")
    private String accountServiceUrl;

    /**
     * Create a bank account for a newly registered user.
     *
     * Calls: POST {account-service}/accounts/create?userId={userId}
     *
     * @param userId the ID of the just-created user
     */
    public void createAccountForUser(Long userId) {
        String url = accountServiceUrl + "/accounts/create?userId=" + userId;

        try {
            restTemplate.postForObject(url, null, Object.class);
            log.info("Account auto-created for userId={}", userId);

        } catch (RestClientException e) {
            // Non-fatal: log the error but do not roll back the user creation.
            // The user can try creating the account manually later.
            log.error(
                "Failed to auto-create account for userId={}. " +
                "Account Service may be unavailable. Error: {}",
                userId, e.getMessage()
            );
        }
    }
}
