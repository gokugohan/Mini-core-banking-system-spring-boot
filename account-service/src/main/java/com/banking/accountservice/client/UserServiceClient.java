package com.banking.accountservice.client;

import com.banking.accountservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * HTTP client for validating users against the User Service.
 *
 * ─── WHY THIS EXISTS ───────────────────────────────────────────────────────
 * The Account Service has no users table. Before performing any account
 * operation for a userId, we must verify that this user actually exists
 * in the User Service. Without this check:
 *
 *   POST /accounts/create?userId=9999   → Account created for a non-existent user!
 *   POST /accounts/9999/deposit         → Deposits money into a ghost account!
 *
 * This client calls the User Service's GET /users/{id} endpoint to confirm
 * the user exists before proceeding with account operations.
 *
 * ─── WHEN IS THIS CALLED? ─────────────────────────────────────────────────
 * Only on explicit account creation (POST /accounts/create).
 * Regular deposit/withdraw/transfer skip this check because:
 *  1. The account must already exist (findByUserId handles that)
 *  2. If an account exists, the user definitively existed at registration time
 *  3. Avoids adding an extra HTTP call to every financial operation
 *
 * ─── CACHING NOTE ─────────────────────────────────────────────────────────
 * In production, cache the user-existence result with a short TTL (e.g., 5min
 * via Spring Cache + Redis) to avoid hitting the User Service on every request.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class UserServiceClient {

    private final RestTemplate restTemplate;

    @Value("${services.user-service.url:http://localhost:8081}")
    private String userServiceUrl;

    /**
     * Verify that a user with the given ID exists in the User Service.
     *
     * Calls: GET {user-service}/users/{userId}
     *
     * @param userId the user ID to validate
     * @throws ResourceNotFoundException if user does not exist (404 from User Service)
     * @throws RuntimeException if User Service is unreachable
     */
    public void validateUserExists(Long userId) {
        String url = userServiceUrl + "/users/" + userId;

        try {
            restTemplate.getForObject(url, Object.class);
            log.debug("User {} validated successfully via User Service", userId);

        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                // User Service confirmed this user does not exist
                throw new ResourceNotFoundException(
                    "User not found with id: " + userId +
                    " (verified against User Service)"
                );
            }
            if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                // The internal call needs a token; log and rethrow
                log.error("Account Service is not authorized to call User Service. " +
                          "Check that internal service calls include a valid JWT.");
                throw new RuntimeException("Internal service authorization failed", e);
            }
            throw new RuntimeException(
                "User Service returned error " + e.getStatusCode() +
                " when checking userId=" + userId, e
            );

        } catch (RestClientException e) {
            // User Service is unreachable - fail open or closed depending on policy.
            // Here we FAIL CLOSED (reject the request) to prevent ghost accounts.
            log.error("Cannot reach User Service to validate userId={}. Error: {}", userId, e.getMessage());
            throw new RuntimeException(
                "User Service is unavailable. Cannot validate user. Please try again later."
            );
        }
    }
}
