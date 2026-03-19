package com.banking.accountservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * DTO for deposit and withdrawal requests.
 * Used by both POST /accounts/{userId}/deposit and POST /accounts/{userId}/withdraw.
 */
@Data
public class DepositWithdrawRequest {

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be at least 0.01")
    private BigDecimal amount;

    /** Optional description for the transaction record */
    private String description;
}
