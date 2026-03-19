package com.banking.userservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * DTO returned after successful login.
 * Contains the JWT bearer token and its expiry duration.
 */
@Data
@AllArgsConstructor
public class LoginResponse {

    /** The JWT token - client must include this in Authorization: Bearer <token> header */
    private String token;

    /** Token type - always "Bearer" for JWT */
    private String tokenType;

    /** Token validity in milliseconds */
    private long expiresIn;

    /** The authenticated user's role (CUSTOMER or ADMIN) */
    private String role;
}
