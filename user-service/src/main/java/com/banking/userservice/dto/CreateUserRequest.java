package com.banking.userservice.dto;

import com.banking.userservice.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * DTO (Data Transfer Object) for the POST /users endpoint.
 *
 * Using a separate DTO instead of the entity directly ensures:
 * 1. We don't expose internal fields (id, createdAt, accountNumber) to the client
 * 2. We can apply validation constraints independently of JPA constraints
 * 3. The API contract is decoupled from the database schema
 */
@Data
public class CreateUserRequest {

    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters")
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Must be a valid email address")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    private String password;

    /** Optional: defaults to CUSTOMER if not provided */
    private User.Role role;
}
