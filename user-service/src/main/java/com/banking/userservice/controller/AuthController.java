package com.banking.userservice.controller;

import com.banking.userservice.dto.LoginRequest;
import com.banking.userservice.dto.LoginResponse;
import com.banking.userservice.security.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentication Controller - handles user login and JWT token issuance.
 *
 * POST /auth/login → authenticate credentials → return JWT token
 *
 * This endpoint is public (no auth required) - configured in SecurityConfig.
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    /**
     * POST /auth/login - Authenticate user and issue JWT token.
     *
     * Authentication flow:
     * 1. AuthenticationManager delegates to DaoAuthenticationProvider
     * 2. DaoAuthenticationProvider calls UserDetailsServiceImpl.loadUserByUsername(email)
     * 3. Fetched user's BCrypt password is compared with the provided password
     * 4. If valid, a JWT is generated and returned
     * 5. If invalid, BadCredentialsException is thrown → 401 Unauthorized
     *
     * @param request email and password
     * @return JWT token + metadata on success, 401 on failure
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        // This throws BadCredentialsException if authentication fails
        // (handled by GlobalExceptionHandler → 401 response)
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),
                        request.getPassword()
                )
        );

        // Extract authenticated user details
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();

        // Extract role from authorities (strip "ROLE_" prefix)
        String role = userDetails.getAuthorities().stream()
                .findFirst()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .orElse("CUSTOMER");

        // Generate signed JWT containing email and role
        String token = jwtService.generateToken(userDetails, role);

        log.info("User logged in successfully: {}", request.getEmail());

        return ResponseEntity.ok(new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                role
        ));
    }
}
