package com.banking.accountservice.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JPA Entity representing a bank account.
 *
 * Design decisions:
 * - One account per user (userId is unique)
 * - Balance uses BigDecimal for financial precision (never use double/float for money)
 * - userId references User Service's user ID (no cross-service foreign key)
 * - Transactions are cascaded: deleting an account removes its transaction history
 */
@Entity
@Table(name = "accounts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * References the user's ID in the User Service.
     * We do NOT use a @ForeignKey across microservices - each service
     * owns its own data and references are by ID only.
     */
    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    /**
     * Current account balance.
     * BigDecimal with precision=15, scale=2 matches the DB column definition.
     * This avoids floating-point rounding errors in financial calculations.
     */
    @Column(nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal balance = BigDecimal.ZERO;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * Transaction history for this account.
     * Lazy loaded to avoid performance issues when only balance is needed.
     */
    @OneToMany(mappedBy = "account", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<Transaction> transactions = new ArrayList<>();
}
