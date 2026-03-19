package com.banking.userservice.dto;

import com.banking.userservice.entity.User;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO for returning user data in API responses.
 *
 * Deliberately excludes the 'password' field to prevent
 * sensitive data from leaking in responses.
 */
@Data
@Builder
public class UserResponse {

    private Long id;
    private String name;
    private String email;
    private String accountNumber;
    private User.Role role;
    private LocalDateTime createdAt;

    /**
     * Static factory method to convert a User entity to a UserResponse DTO.
     * Centralizes the mapping logic to keep it DRY.
     *
     * @param user the JPA entity from the database
     * @return a safe response DTO (no password)
     */
    public static UserResponse from(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .accountNumber(user.getAccountNumber())
                .role(user.getRole())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
