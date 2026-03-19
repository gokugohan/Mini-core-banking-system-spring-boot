package com.banking.accountservice.controller;

import com.banking.accountservice.dto.*;
import com.banking.accountservice.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for account and transaction operations.
 *
 * Base URL: /accounts
 *
 * Endpoints:
 * - POST   /accounts/create           → create account (internal use)
 * - GET    /accounts/{userId}          → get balance
 * - POST   /accounts/{userId}/deposit  → deposit money
 * - POST   /accounts/{userId}/withdraw → withdraw money (JWT required)
 * - POST   /accounts/transfer          → transfer between users (JWT required)
 * - GET    /accounts/{userId}/transactions → transaction history
 */
@RestController
@RequestMapping("/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    /**
     * POST /accounts/create - Create a new account for a user.
     * Called by the User Service or admin after user registration.
     */
    @PostMapping("/create")
    public ResponseEntity<AccountResponse> createAccount(@RequestParam Long userId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountService.createAccount(userId));
    }

    /**
     * GET /accounts/{userId} - Get account balance.
     *
     * @param userId the user's ID
     * @return account info including current balance
     */
    @GetMapping("/{userId}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable Long userId) {
        return ResponseEntity.ok(accountService.getAccount(userId));
    }

    /**
     * POST /accounts/{userId}/deposit - Deposit money into account.
     *
     * Requires authentication. Any authenticated user can deposit
     * into any account (e.g., a user can receive a deposit from a teller).
     *
     * @param userId the target user's ID
     * @param request amount and optional description
     * @return transaction record
     */
    @PostMapping("/{userId}/deposit")
    public ResponseEntity<TransactionResponse> deposit(
            @PathVariable Long userId,
            @Valid @RequestBody DepositWithdrawRequest request) {
        return ResponseEntity.ok(accountService.deposit(userId, request));
    }

    /**
     * POST /accounts/{userId}/withdraw - Withdraw money from account.
     *
     * Requires authentication. JWT must be valid (enforced by security config).
     * Returns 422 if insufficient funds.
     *
     * @param userId the account owner's user ID
     * @param request amount and optional description
     * @return transaction record
     */
    @PostMapping("/{userId}/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @PathVariable Long userId,
            @Valid @RequestBody DepositWithdrawRequest request) {
        return ResponseEntity.ok(accountService.withdraw(userId, request));
    }

    /**
     * POST /accounts/transfer - Transfer money between two users.
     *
     * Atomic operation: either both accounts are updated or neither is.
     * Requires authentication. Returns 422 if insufficient funds.
     *
     * @param request fromUserId, toUserId, amount, optional description
     * @return list of transaction records [TRANSFER_OUT, TRANSFER_IN]
     */
    @PostMapping("/transfer")
    public ResponseEntity<List<TransactionResponse>> transfer(
            @Valid @RequestBody TransferRequest request) {
        return ResponseEntity.ok(accountService.transfer(request));
    }

    /**
     * GET /accounts/{userId}/transactions - Get transaction history.
     *
     * Returns all transactions for the user's account, most recent first.
     * Admin can view any user's history.
     *
     * @param userId the account owner's user ID
     * @return list of transaction records
     */
    @GetMapping("/{userId}/transactions")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == #userId.toString()")
    public ResponseEntity<List<TransactionResponse>> getTransactions(@PathVariable Long userId) {
        return ResponseEntity.ok(accountService.getTransactions(userId));
    }
}
