package com.banking.accountservice.dto;

import com.banking.accountservice.entity.Transaction;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO for returning transaction records in API responses.
 */
@Data
@Builder
public class TransactionResponse {

    private Long id;
    private Long accountId;
    private String type;        // DEPOSIT, WITHDRAWAL, TRANSFER_IN, TRANSFER_OUT
    private BigDecimal amount;
    private String description;
    private LocalDateTime createdAt;

    /** Convert Transaction entity to response DTO */
    public static TransactionResponse from(Transaction tx) {
        return TransactionResponse.builder()
                .id(tx.getId())
                .accountId(tx.getAccount().getId())
                .type(tx.getType().name())
                .amount(tx.getAmount())
                .description(tx.getDescription())
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
