package com.banking.userservice;

import com.banking.userservice.dto.CreateUserRequest;
import com.banking.userservice.dto.UserResponse;
import com.banking.userservice.entity.User;
import com.banking.userservice.exception.DuplicateResourceException;
import com.banking.userservice.repository.UserRepository;
import com.banking.userservice.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for UserService.
 * Uses Mockito to mock dependencies (no database or Spring context needed).
 * Focuses on business logic correctness.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private CreateUserRequest validRequest;

    @BeforeEach
    void setUp() {
        validRequest = new CreateUserRequest();
        validRequest.setName("Alice Smith");
        validRequest.setEmail("alice@example.com");
        validRequest.setPassword("securepass123");
    }

    @Test
    @DisplayName("createUser: should create user successfully with default CUSTOMER role")
    void createUser_success_defaultCustomerRole() {
        // Arrange
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$hashed_password");

        User savedUser = User.builder()
                .id(1L)
                .name("Alice Smith")
                .email("alice@example.com")
                .password("$2a$10$hashed_password")
                .accountNumber("ACC1234567890")
                .role(User.Role.CUSTOMER)
                .createdAt(LocalDateTime.now())
                .build();
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        // Act
        UserResponse response = userService.createUser(validRequest);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getName()).isEqualTo("Alice Smith");
        assertThat(response.getEmail()).isEqualTo("alice@example.com");
        assertThat(response.getRole()).isEqualTo(User.Role.CUSTOMER);
        assertThat(response.getAccountNumber()).startsWith("ACC");

        // Verify password was encoded (never stored in plaintext)
        verify(passwordEncoder).encode("securepass123");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("createUser: should throw DuplicateResourceException for existing email")
    void createUser_throwsException_whenEmailAlreadyExists() {
        // Arrange
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> userService.createUser(validRequest))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("alice@example.com");

        // Verify no user was saved
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("createUser: generated account number should start with ACC and be unique")
    void createUser_generatesUniqueAccountNumber() {
        // Arrange: first account number is taken, second is unique
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.existsByAccountNumber(anyString()))
                .thenReturn(true)   // First attempt: taken
                .thenReturn(false); // Second attempt: available

        when(passwordEncoder.encode(anyString())).thenReturn("hashed");

        User savedUser = User.builder().id(1L).name("Alice").email("alice@example.com")
                .password("hashed").accountNumber("ACC9876543210")
                .role(User.Role.CUSTOMER).createdAt(LocalDateTime.now()).build();
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        // Act
        UserResponse response = userService.createUser(validRequest);

        // Assert: existsByAccountNumber called twice (retry on collision)
        verify(userRepository, times(2)).existsByAccountNumber(anyString());
        assertThat(response.getAccountNumber()).startsWith("ACC");
    }
}
