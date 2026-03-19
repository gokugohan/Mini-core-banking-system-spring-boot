package com.banking.userservice.controller;

import com.banking.userservice.dto.CreateUserRequest;
import com.banking.userservice.dto.UpdateUserRequest;
import com.banking.userservice.dto.UserResponse;
import com.banking.userservice.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for user management operations.
 *
 * Base URL: /users
 * - POST   /users       → create user (public)
 * - GET    /users/{id}  → get user by ID (authenticated)
 * - PUT    /users/{id}  → update user (owner or admin)
 * - DELETE /users/{id}  → delete user (admin only)
 */
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * POST /users - Register a new user.
     *
     * Public endpoint - no authentication required for registration.
     * @Valid triggers Bean Validation on the request body.
     *
     * @param request user creation data (name, email, password, optional role)
     * @return 201 Created with the new user's data
     */
    @PostMapping
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        UserResponse response = userService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * GET /users/{id} - Retrieve a user's profile.
     *
     * Requires authentication. Users can view their own profile;
     * admins can view any profile.
     *
     * @param id the user's ID from the path variable
     * @return 200 OK with user data, or 404 if not found
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or #id == authentication.principal.username")
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    /**
     * PUT /users/{id} - Update user profile.
     *
     * All fields are optional (partial update semantics).
     * Only admins or the user themselves can update their profile.
     *
     * @param id the user's ID
     * @param request fields to update
     * @return 200 OK with updated user data
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or #id == authentication.principal.username")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request) {
        return ResponseEntity.ok(userService.updateUser(id, request));
    }

    /**
     * DELETE /users/{id} - Delete a user account.
     *
     * Restricted to ADMIN role only.
     * Returns 204 No Content on success (nothing to return after deletion).
     *
     * @param id the user's ID to delete
     * @return 204 No Content
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}
