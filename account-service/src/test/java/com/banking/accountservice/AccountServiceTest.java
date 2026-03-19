package com.banking.accountservice;

import com.banking.accountservice.dto.DepositWithdrawRequest;
import com.banking.accountservice.dto.TransactionResponse;
import com.banking.accountservice.dto.TransferRequest;
import com.banking.accountservice.entity.Account;
import com.banking.accountservice.entity.Transaction;
import com.banking.accountservice.exception.InsufficientFundsException;
import com.banking.accountservice.exception.ResourceNotFoundException;
import com.banking.accountservice.repository.AccountRepository;
import com.banking.accountservice.repository.TransactionRepository;
import com.banking.accountservice.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for AccountService.
 * Tests deposit, withdrawal, and transfer business logic.
 */
@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private AccountService accountService;

    private Account aliceAccount;
    private Account bobAccount;

    @BeforeEach
    void setUp() {
        aliceAccount = Account.builder()
                .id(1L).userId(1L)
                .balance(new BigDecimal("1000.00"))
                .createdAt(LocalDateTime.now())
                .build();

        bobAccount = Account.builder()
                .id(2L).userId(2L)
                .balance(new BigDecimal("500.00"))
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("deposit: should increase balance by exact amount")
    void deposit_increasesBalance() {
        when(accountRepository.findByUserId(1L)).thenReturn(Optional.of(aliceAccount));
        when(accountRepository.save(any())).thenReturn(aliceAccount);

        Transaction mockTx = buildTransaction(aliceAccount, Transaction.TransactionType.DEPOSIT, "500.00");
        when(transactionRepository.save(any())).thenReturn(mockTx);

        DepositWithdrawRequest request = new DepositWithdrawRequest();
        request.setAmount(new BigDecimal("500.00"));

        TransactionResponse response = accountService.deposit(1L, request);

        // Balance should increase: 1000 + 500 = 1500
        assertThat(aliceAccount.getBalance()).isEqualByComparingTo("1500.00");
        assertThat(response.getType()).isEqualTo("DEPOSIT");
        verify(accountRepository).save(aliceAccount);
    }

    @Test
    @DisplayName("withdraw: should decrease balance when funds are sufficient")
    void withdraw_decreasesBalance_whenFundsSufficient() {
        when(accountRepository.findByUserId(1L)).thenReturn(Optional.of(aliceAccount));
        when(accountRepository.save(any())).thenReturn(aliceAccount);

        Transaction mockTx = buildTransaction(aliceAccount, Transaction.TransactionType.WITHDRAWAL, "300.00");
        when(transactionRepository.save(any())).thenReturn(mockTx);

        DepositWithdrawRequest request = new DepositWithdrawRequest();
        request.setAmount(new BigDecimal("300.00"));

        TransactionResponse response = accountService.withdraw(1L, request);

        // Balance should decrease: 1000 - 300 = 700
        assertThat(aliceAccount.getBalance()).isEqualByComparingTo("700.00");
        assertThat(response.getType()).isEqualTo("WITHDRAWAL");
    }

    @Test
    @DisplayName("withdraw: should throw InsufficientFundsException when balance < amount")
    void withdraw_throwsException_whenInsufficientFunds() {
        when(accountRepository.findByUserId(1L)).thenReturn(Optional.of(aliceAccount));

        DepositWithdrawRequest request = new DepositWithdrawRequest();
        request.setAmount(new BigDecimal("9999.00")); // More than 1000 balance

        assertThatThrownBy(() -> accountService.withdraw(1L, request))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessageContaining("Insufficient funds");

        // Verify no save happened
        verify(accountRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("transfer: should atomically debit sender and credit receiver")
    void transfer_debitsSenderAndCreditsReceiver() {
        when(accountRepository.findByUserId(1L)).thenReturn(Optional.of(aliceAccount));
        when(accountRepository.findByUserId(2L)).thenReturn(Optional.of(bobAccount));
        when(accountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Transaction outTx = buildTransaction(aliceAccount, Transaction.TransactionType.TRANSFER_OUT, "200.00");
        Transaction inTx = buildTransaction(bobAccount, Transaction.TransactionType.TRANSFER_IN, "200.00");
        when(transactionRepository.save(any()))
                .thenReturn(outTx)
                .thenReturn(inTx);

        TransferRequest request = new TransferRequest();
        request.setFromUserId(1L);
        request.setToUserId(2L);
        request.setAmount(new BigDecimal("200.00"));

        List<TransactionResponse> responses = accountService.transfer(request);

        // Alice: 1000 - 200 = 800
        assertThat(aliceAccount.getBalance()).isEqualByComparingTo("800.00");
        // Bob: 500 + 200 = 700
        assertThat(bobAccount.getBalance()).isEqualByComparingTo("700.00");

        // Two transaction records created
        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).getType()).isEqualTo("TRANSFER_OUT");
        assertThat(responses.get(1).getType()).isEqualTo("TRANSFER_IN");
    }

    @Test
    @DisplayName("transfer: should throw IllegalArgumentException when transferring to self")
    void transfer_throwsException_whenSelfTransfer() {
        TransferRequest request = new TransferRequest();
        request.setFromUserId(1L);
        request.setToUserId(1L);  // Same user
        request.setAmount(new BigDecimal("100.00"));

        assertThatThrownBy(() -> accountService.transfer(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("yourself");
    }

    @Test
    @DisplayName("getAccount: should throw ResourceNotFoundException for unknown userId")
    void getAccount_throwsException_whenAccountNotFound() {
        when(accountRepository.findByUserId(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getAccount(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
    }

    // ─── Test Helpers ──────────────────────────────────────────────────────────

    private Transaction buildTransaction(Account account, Transaction.TransactionType type, String amount) {
        return Transaction.builder()
                .id(1L).account(account).type(type)
                .amount(new BigDecimal(amount))
                .createdAt(LocalDateTime.now())
                .build();
    }
}
