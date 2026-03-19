package com.banking.accountservice.repository;

import com.banking.accountservice.entity.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for Transaction entities.
 * Supports paginated queries for transaction history.
 */
@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /**
     * Get all transactions for a specific account, sorted by date descending.
     * Paginated to handle accounts with many transactions efficiently.
     *
     * @param accountId the account's primary key
     * @param pageable pagination and sorting parameters
     * @return page of transactions
     */
    Page<Transaction> findByAccountIdOrderByCreatedAtDesc(Long accountId, Pageable pageable);

    /**
     * Get all transactions for a specific account (unpaginated).
     * Use with caution for accounts with many transactions.
     */
    List<Transaction> findByAccountIdOrderByCreatedAtDesc(Long accountId);
}
