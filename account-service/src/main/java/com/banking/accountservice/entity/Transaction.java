package com.banking.accountservice.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * JPA Entity representing an immutable financial transaction record.
 *
 * Each financial operation (deposit, withdrawal, transfer) creates one or more
 * Transaction records. These records are NEVER modified or deleted - they form
 * the immutable audit log of all account activity.
 *
 * For transfers: two records are created
 * - TRANSFER_OUT on the sender's account
 * - TRANSFER_IN on the receiver's account
 */
@Entity
@Table(name = "transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The account this transaction belongs to */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    /**
     * Transaction type:
     * - DEPOSIT: money added to account
     * - WITHDRAWAL: money removed from account
     * - TRANSFER_IN: received money from another account
     * - TRANSFER_OUT: sent money to another account
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    /**
     * Amount is always positive. The type field indicates the direction
     * (in vs out). This simplifies reporting and avoids sign confusion.
     */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    /** Human-readable description (e.g., "Transfer to ACC1234567890") */
    @Column(length = 255)
    private String description;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Enum for all possible transaction types */
    public enum TransactionType {
        DEPOSIT,
        WITHDRAWAL,
        TRANSFER_IN,
        TRANSFER_OUT
    }
}
