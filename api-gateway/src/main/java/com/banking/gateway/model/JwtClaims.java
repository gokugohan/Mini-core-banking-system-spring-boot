package com.banking.gateway.model;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * Holds extracted JWT claims used in gateway filters.
 */
@Data
@AllArgsConstructor
public class JwtClaims {
    private String email;
    private String role;
}
