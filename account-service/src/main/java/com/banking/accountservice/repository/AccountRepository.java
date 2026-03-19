package com.banking.accountservice.repository;

import com.banking.accountservice.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for Account entities.
 * Provides CRUD operations + custom finders for user-based lookups.
 */
@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    /**
     * Find account by the user's ID.
     * Each user has exactly one account (enforced by UNIQUE constraint on user_id).
     *
     * @param userId the user's ID from the User Service
     * @return the user's account, or empty if no account created yet
     */
    Optional<Account> findByUserId(Long userId);

    /**
     * Check if an account exists for a given user.
     * Used to prevent duplicate account creation.
     */
    boolean existsByUserId(Long userId);
}
