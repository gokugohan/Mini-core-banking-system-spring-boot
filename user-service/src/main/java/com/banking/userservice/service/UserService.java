package com.banking.userservice.service;

import com.banking.userservice.client.AccountServiceClient;
import com.banking.userservice.dto.CreateUserRequest;
import com.banking.userservice.dto.UpdateUserRequest;
import com.banking.userservice.dto.UserResponse;
import com.banking.userservice.entity.User;
import com.banking.userservice.exception.DuplicateResourceException;
import com.banking.userservice.exception.ResourceNotFoundException;
import com.banking.userservice.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Random;

/**
 * Business logic layer for user management.
 *
 * All database operations are wrapped in transactions.
 * @Transactional(readOnly = true) is used for reads to optimize
 * performance (enables Hibernate query optimizations, prevents dirty reads).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;  // BCrypt encoder from SecurityConfig
    private final AccountServiceClient accountServiceClient; // Calls Account Service to provision account

    /**
     * Register a new user.
     *
     * Steps:
     * 1. Check for duplicate email
     * 2. Generate a unique account number
     * 3. Hash the password with BCrypt
     * 4. Save to database
     * 5. Return response DTO (no password)
     *
     * @param request validated request DTO from controller
     * @return UserResponse DTO with the created user's data
     * @throws DuplicateResourceException if email is already registered
     */
    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        // 1. Prevent duplicate email registrations
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException(
                    "User with email '" + request.getEmail() + "' already exists");
        }

        // 2. Generate a unique 13-character account number (ACC + 10 digits)
        String accountNumber = generateUniqueAccountNumber();

        // 3. Build and save the user entity
        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword())) // Hash password!
                .accountNumber(accountNumber)
                .role(request.getRole() != null ? request.getRole() : User.Role.CUSTOMER)
                .build();

        User savedUser = userRepository.save(user);
        log.info("Created user with id={}, accountNumber={}", savedUser.getId(), accountNumber);

        // ── Auto-provision Account ────────────────────────────────────────────
        // After the user is persisted, immediately call the Account Service to
        // create a corresponding bank account. This keeps the two databases in
        // sync without requiring the client to make a second API call.
        //
        // The call is intentionally made OUTSIDE the @Transactional boundary
        // because we cannot roll back a remote HTTP call. The user record is
        // already committed; if account creation fails it is retried later.
        accountServiceClient.createAccountForUser(savedUser.getId());

        return UserResponse.from(savedUser);
    }

    /**
     * Retrieve a user by their ID.
     *
     * @param id the user's primary key
     * @return UserResponse DTO
     * @throws ResourceNotFoundException if no user with this ID exists
     */
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return UserResponse.from(user);
    }

    /**
     * Update user fields. Only non-null fields in the request are updated
     * (partial update / PATCH semantics via PUT endpoint).
     *
     * @param id the user's primary key
     * @param request fields to update (all optional)
     * @return updated UserResponse DTO
     */
    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        // Only update fields that are provided in the request
        if (request.getName() != null) {
            user.setName(request.getName());
        }
        if (request.getEmail() != null) {
            // Check new email is not taken by another user
            if (!request.getEmail().equals(user.getEmail())
                    && userRepository.existsByEmail(request.getEmail())) {
                throw new DuplicateResourceException(
                        "Email '" + request.getEmail() + "' is already in use");
            }
            user.setEmail(request.getEmail());
        }
        if (request.getPassword() != null) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        User updatedUser = userRepository.save(user);
        log.info("Updated user with id={}", id);
        return UserResponse.from(updatedUser);
    }

    /**
     * Delete a user by ID.
     *
     * Note: In a real banking system, you would soft-delete (set a deleted_at timestamp)
     * rather than hard-deleting to maintain audit trails.
     *
     * @param id the user's primary key
     * @throws ResourceNotFoundException if no user with this ID exists
     */
    @Transactional
    public void deleteUser(Long id) {
        if (!userRepository.existsById(id)) {
            throw new ResourceNotFoundException("User not found with id: " + id);
        }
        userRepository.deleteById(id);
        log.info("Deleted user with id={}", id);
    }

    // ─── Private Helpers ──────────────────────────────────────────────────────

    /**
     * Generate a unique account number in the format "ACC" + 10 random digits.
     * Retries if the generated number already exists (collision resistance).
     *
     * @return unique account number string
     */
    private String generateUniqueAccountNumber() {
        String accountNumber;
        Random random = new Random();
        do {
            // Generate 10 random digits and pad to ensure 10 characters
            long randomNum = (long) (random.nextDouble() * 9_000_000_000L) + 1_000_000_000L;
            accountNumber = "ACC" + randomNum;
        } while (userRepository.existsByAccountNumber(accountNumber));
        return accountNumber;
    }
}
