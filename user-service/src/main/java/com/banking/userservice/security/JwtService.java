package com.banking.userservice.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Service for creating and validating JSON Web Tokens (JWT).
 *
 * JWTs are stateless authentication tokens. After login, the server issues
 * a signed token. On subsequent requests, the client sends this token and
 * the server validates the signature - no session storage needed.
 *
 * Token structure: header.payload.signature (Base64URL encoded)
 * - Header: algorithm (HS256) and token type
 * - Payload: claims (subject=email, role, issued-at, expiration)
 * - Signature: HMAC-SHA256(header + payload, secret key)
 */
@Service
@Slf4j
public class JwtService {

    /** Secret key loaded from application.yml - must be 256+ bits for HS256 */
    @Value("${jwt.secret}")
    private String jwtSecret;

    /** Token validity period in milliseconds (default: 24 hours) */
    @Value("${jwt.expiration}")
    private long jwtExpiration;

    /**
     * Extract the subject (email) from a JWT token.
     *
     * @param token the JWT string
     * @return the email stored as the token subject
     */
    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    /**
     * Extract the user's role from the JWT custom claims.
     *
     * @param token the JWT string
     * @return role string (e.g., "CUSTOMER" or "ADMIN")
     */
    public String extractRole(String token) {
        return extractClaim(token, claims -> claims.get("role", String.class));
    }

    /**
     * Extract a specific claim using a resolver function.
     * Generic method that avoids code duplication for each claim type.
     */
    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    /**
     * Generate a JWT token for a successfully authenticated user.
     * Includes the user's role as a custom claim for RBAC at the gateway.
     *
     * @param userDetails Spring Security user details
     * @param role the user's role to embed in the token
     * @return signed JWT string
     */
    public String generateToken(UserDetails userDetails, String role) {
        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("role", role);  // Custom claim for role-based access control
        return buildToken(extraClaims, userDetails.getUsername(), jwtExpiration);
    }

    /**
     * Validate that the token:
     * 1. Belongs to the expected user (subject matches)
     * 2. Has not expired
     *
     * @param token the JWT to validate
     * @param userDetails the user to validate against
     * @return true if the token is valid
     */
    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String email = extractEmail(token);
        return (email.equals(userDetails.getUsername())) && !isTokenExpired(token);
    }

    /** Returns the configured expiration duration in milliseconds */
    public long getExpirationMs() {
        return jwtExpiration;
    }

    // ─── Private Helpers ──────────────────────────────────────────────────────

    private String buildToken(Map<String, Object> extraClaims, String subject, long expiration) {
        return Jwts.builder()
                .claims(extraClaims)
                .subject(subject)                                          // User's email
                .issuedAt(new Date(System.currentTimeMillis()))           // Token creation time
                .expiration(new Date(System.currentTimeMillis() + expiration)) // Expiry time
                .signWith(getSigningKey())                                 // Sign with HMAC-SHA256
                .compact();
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    /**
     * Parse and validate the token signature, returning all claims.
     * Throws JwtException if the token is tampered with or expired.
     */
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())  // Verify HMAC signature
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Decode the Base64-encoded secret and create an HMAC-SHA256 signing key.
     * The key must be at least 256 bits (32 bytes) for HS256.
     */
    private SecretKey getSigningKey() {
        byte[] keyBytes = Base64.getDecoder().decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
