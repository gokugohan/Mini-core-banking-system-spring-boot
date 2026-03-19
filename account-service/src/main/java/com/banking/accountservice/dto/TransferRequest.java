package com.banking.accountservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * DTO for money transfer between two users.
 * Used by POST /accounts/transfer.
 */
@Data
public class TransferRequest {

    @NotNull(message = "Sender user ID is required")
    private Long fromUserId;

    @NotNull(message = "Recipient user ID is required")
    private Long toUserId;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be at least 0.01")
    private BigDecimal amount;

    /** Optional description for the transaction records */
    private String description;
}
