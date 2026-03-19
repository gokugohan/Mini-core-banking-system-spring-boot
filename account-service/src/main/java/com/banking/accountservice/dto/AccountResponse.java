package com.banking.accountservice.dto;

import com.banking.accountservice.entity.Account;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO for returning account information in API responses.
 */
@Data
@Builder
public class AccountResponse {

    private Long id;
    private Long userId;
    private BigDecimal balance;
    private LocalDateTime createdAt;

    /** Convert Account entity to response DTO */
    public static AccountResponse from(Account account) {
        return AccountResponse.builder()
                .id(account.getId())
                .userId(account.getUserId())
                .balance(account.getBalance())
                .createdAt(account.getCreatedAt())
                .build();
    }
}
