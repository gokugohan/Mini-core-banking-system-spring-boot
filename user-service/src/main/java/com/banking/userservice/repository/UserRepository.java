package com.banking.userservice.repository;

import com.banking.userservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for User entities.
 *
 * Spring automatically implements all standard CRUD operations:
 * - save(), findById(), findAll(), deleteById(), existsById(), etc.
 *
 * We add custom finder methods using Spring Data's method naming convention.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Find a user by their email address.
     * Used during login to load the UserDetails for authentication.
     *
     * @param email the user's email address
     * @return Optional containing the user if found, empty otherwise
     */
    Optional<User> findByEmail(String email);

    /**
     * Check if an email is already registered.
     * Used during user creation to prevent duplicate registrations.
     *
     * @param email the email to check
     * @return true if a user with this email exists
     */
    boolean existsByEmail(String email);

    /**
     * Check if an account number is already in use.
     * Used during account number generation to ensure uniqueness.
     *
     * @param accountNumber the account number to check
     * @return true if already taken
     */
    boolean existsByAccountNumber(String accountNumber);
}
