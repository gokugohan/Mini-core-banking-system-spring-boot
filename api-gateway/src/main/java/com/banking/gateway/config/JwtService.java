package com.banking.gateway.config;

import com.banking.gateway.model.JwtClaims;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;

/**
 * JWT utility for the API Gateway.
 *
 * The gateway validates tokens but does NOT issue them.
 * Uses the same shared secret as the User Service.
 */
@Component
@Slf4j
public class JwtService {

    @Value("${jwt.secret}")
    private String jwtSecret;

    /**
     * Extract and validate JWT claims from a token string.
     *
     * @param token the JWT (without "Bearer " prefix)
     * @return JwtClaims containing email and role
     * @throws io.jsonwebtoken.JwtException if token is invalid/expired
     */
    public JwtClaims extractClaims(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();

        // Validate expiration explicitly
        if (claims.getExpiration().before(new Date())) {
            throw new io.jsonwebtoken.ExpiredJwtException(null, claims, "Token has expired");
        }

        String email = claims.getSubject();
        String role = claims.get("role", String.class);

        return new JwtClaims(email, role);
    }

    /**
     * Validate token without throwing (returns false on invalid token).
     * Used to check if a token is present and valid before routing.
     *
     * @param token the JWT string
     * @return true if the token is valid and not expired
     */
    public boolean isValid(String token) {
        try {
            extractClaims(token);
            return true;
        } catch (Exception e) {
            log.debug("Token validation failed: {}", e.getMessage());
            return false;
        }
    }

    private SecretKey getSigningKey() {
        byte[] keyBytes = Base64.getDecoder().decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
