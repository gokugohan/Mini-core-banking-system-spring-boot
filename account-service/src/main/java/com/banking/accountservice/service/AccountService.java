package com.banking.accountservice.service;

import com.banking.accountservice.client.UserServiceClient;
import com.banking.accountservice.dto.*;
import com.banking.accountservice.entity.Account;
import com.banking.accountservice.entity.Transaction;
import com.banking.accountservice.exception.InsufficientFundsException;
import com.banking.accountservice.exception.ResourceNotFoundException;
import com.banking.accountservice.repository.AccountRepository;
import com.banking.accountservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Business logic for all account operations.
 *
 * Critical design decisions:
 *
 * 1. @Transactional on write operations: Ensures atomicity.
 *    If anything fails (e.g., creating the TRANSFER_OUT record but not TRANSFER_IN),
 *    the entire operation is rolled back - no money is lost or created.
 *
 * 2. BigDecimal arithmetic: Never use double/float for financial calculations.
 *    BigDecimal.compareTo() is used instead of equals() because equals() considers
 *    scale (0.10 != 0.1 with equals(), but 0 with compareTo()).
 *
 * 3. Pessimistic locking note: In production, you would add @Lock(PESSIMISTIC_WRITE)
 *    to findByUserId to prevent race conditions in concurrent transfers.
 *    Omitted here for clarity, but essential for real banking systems.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccountService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final UserServiceClient userServiceClient; // Validates userId against User Service

    /**
     * Create a new account for a user.
     * Called when a new user registers (either directly or via the User Service).
     *
     * @param userId the user's ID from the User Service
     * @return the created account DTO
     */
    @Transactional
    public AccountResponse createAccount(Long userId) {
        if (accountRepository.existsByUserId(userId)) {
            throw new IllegalArgumentException("Account already exists for userId: " + userId);
        }

        // ── Cross-service validation ──────────────────────────────────────────
        // Before creating an account, confirm the user actually exists in the
        // User Service. This prevents orphaned accounts for phantom user IDs.
        // Throws ResourceNotFoundException (404) if the user doesn't exist.
        userServiceClient.validateUserExists(userId);

        Account account = Account.builder()
                .userId(userId)
                .balance(BigDecimal.ZERO)
                .build();

        Account saved = accountRepository.save(account);
        log.info("Created account for userId={}, accountId={}", userId, saved.getId());
        return AccountResponse.from(saved);
    }

    /**
     * Get the current balance and account info for a user.
     *
     * @param userId the user's ID
     * @return account information including current balance
     */
    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long userId) {
        Account account = findAccountByUserId(userId);
        return AccountResponse.from(account);
    }

    /**
     * Deposit money into a user's account.
     *
     * Steps:
     * 1. Find the account
     * 2. Add the amount to the balance
     * 3. Create a DEPOSIT transaction record
     * 4. Return the transaction details
     *
     * @param userId the recipient user's ID
     * @param request amount and optional description
     * @return transaction record
     */
    @Transactional
    public TransactionResponse deposit(Long userId, DepositWithdrawRequest request) {
        Account account = findAccountByUserId(userId);

        // Add amount to balance
        account.setBalance(account.getBalance().add(request.getAmount()));
        accountRepository.save(account);

        // Record the transaction for audit trail
        Transaction tx = Transaction.builder()
                .account(account)
                .type(Transaction.TransactionType.DEPOSIT)
                .amount(request.getAmount())
                .description(request.getDescription() != null
                        ? request.getDescription() : "Deposit")
                .build();

        Transaction saved = transactionRepository.save(tx);
        log.info("Deposit: userId={}, amount={}, newBalance={}",
                userId, request.getAmount(), account.getBalance());
        return TransactionResponse.from(saved);
    }

    /**
     * Withdraw money from a user's account.
     *
     * Validates sufficient balance before processing.
     * Using BigDecimal.compareTo() for numeric comparison (not equals()).
     *
     * @param userId the account owner's user ID
     * @param request amount and optional description
     * @return transaction record
     * @throws InsufficientFundsException if balance < amount
     */
    @Transactional
    public TransactionResponse withdraw(Long userId, DepositWithdrawRequest request) {
        Account account = findAccountByUserId(userId);

        // Check sufficient balance (compareTo returns -1 if balance < amount)
        if (account.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientFundsException(
                    String.format("Insufficient funds. Available: %.2f, Requested: %.2f",
                            account.getBalance(), request.getAmount()));
        }

        // Deduct from balance
        account.setBalance(account.getBalance().subtract(request.getAmount()));
        accountRepository.save(account);

        // Record withdrawal transaction
        Transaction tx = Transaction.builder()
                .account(account)
                .type(Transaction.TransactionType.WITHDRAWAL)
                .amount(request.getAmount())
                .description(request.getDescription() != null
                        ? request.getDescription() : "Withdrawal")
                .build();

        Transaction saved = transactionRepository.save(tx);
        log.info("Withdrawal: userId={}, amount={}, newBalance={}",
                userId, request.getAmount(), account.getBalance());
        return TransactionResponse.from(saved);
    }

    /**
     * Transfer money between two accounts.
     *
     * This is a critical atomic operation:
     * - Both the debit (TRANSFER_OUT) and credit (TRANSFER_IN) must succeed together
     * - If any step fails, @Transactional ensures a full rollback
     * - Creates two transaction records (one per account) for complete audit trail
     *
     * @param request fromUserId, toUserId, amount, optional description
     * @return list of [TRANSFER_OUT record, TRANSFER_IN record]
     * @throws InsufficientFundsException if sender has insufficient funds
     * @throws IllegalArgumentException if transferring to self
     */
    @Transactional
    public List<TransactionResponse> transfer(TransferRequest request) {
        // Validate: cannot transfer to yourself
        if (request.getFromUserId().equals(request.getToUserId())) {
            throw new IllegalArgumentException("Cannot transfer money to yourself");
        }

        Account senderAccount = findAccountByUserId(request.getFromUserId());
        Account receiverAccount = findAccountByUserId(request.getToUserId());

        // Check sender has sufficient funds
        if (senderAccount.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientFundsException(
                    String.format("Insufficient funds. Available: %.2f, Requested: %.2f",
                            senderAccount.getBalance(), request.getAmount()));
        }

        String desc = request.getDescription() != null ? request.getDescription() : "Transfer";

        // Debit sender
        senderAccount.setBalance(senderAccount.getBalance().subtract(request.getAmount()));
        accountRepository.save(senderAccount);

        // Credit receiver
        receiverAccount.setBalance(receiverAccount.getBalance().add(request.getAmount()));
        accountRepository.save(receiverAccount);

        // Create TRANSFER_OUT record for sender
        Transaction outTx = Transaction.builder()
                .account(senderAccount)
                .type(Transaction.TransactionType.TRANSFER_OUT)
                .amount(request.getAmount())
                .description(desc + " → userId:" + request.getToUserId())
                .build();

        // Create TRANSFER_IN record for receiver
        Transaction inTx = Transaction.builder()
                .account(receiverAccount)
                .type(Transaction.TransactionType.TRANSFER_IN)
                .amount(request.getAmount())
                .description(desc + " ← userId:" + request.getFromUserId())
                .build();

        Transaction savedOut = transactionRepository.save(outTx);
        Transaction savedIn = transactionRepository.save(inTx);

        log.info("Transfer: from userId={} to userId={}, amount={}",
                request.getFromUserId(), request.getToUserId(), request.getAmount());

        return List.of(TransactionResponse.from(savedOut), TransactionResponse.from(savedIn));
    }

    /**
     * Get transaction history for a user's account.
     * Returns most recent transactions first.
     *
     * @param userId the account owner's user ID
     * @return list of transaction records
     */
    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactions(Long userId) {
        Account account = findAccountByUserId(userId);
        return transactionRepository
                .findByAccountIdOrderByCreatedAtDesc(account.getId())
                .stream()
                .map(TransactionResponse::from)
                .collect(Collectors.toList());
    }

    // ─── Private Helpers ──────────────────────────────────────────────────────

    private Account findAccountByUserId(Long userId) {
        return accountRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Account not found for userId: " + userId));
    }
}
