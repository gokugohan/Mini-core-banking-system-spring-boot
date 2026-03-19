package com.banking.userservice.service;

import com.banking.userservice.entity.User;
import com.banking.userservice.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Spring Security UserDetailsService implementation.
 *
 * Spring Security calls loadUserByUsername() during the authentication process
 * (when AuthenticationManager.authenticate() is called in AuthController).
 * It fetches the user from the database so Spring can verify the password.
 *
 * The "username" in Spring Security corresponds to "email" in our system.
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository userRepository;

    /**
     * Load user by email address for Spring Security authentication.
     *
     * @param email the email used as login username
     * @return Spring Security UserDetails with authorities
     * @throws UsernameNotFoundException if no user with this email exists
     */
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found with email: " + email));

        // Convert our Role enum to Spring Security GrantedAuthority
        // Spring Security expects roles to be prefixed with "ROLE_" for hasRole() checks
        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPassword())   // BCrypt-hashed password for Spring to verify
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())))
                .build();
    }
}
