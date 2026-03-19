-- ============================================================
-- Account Service Database Schema
-- Creates 'accounts' and 'transactions' tables.
-- ============================================================

-- Accounts table: stores the balance for each user
-- One-to-one relationship with a user (via userId from User Service)
CREATE TABLE IF NOT EXISTS accounts (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT NOT NULL UNIQUE,          -- References User.id in user-service (no FK across services)
    balance    DECIMAL(15, 2) NOT NULL DEFAULT 0.00,  -- Current balance with 2 decimal places
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Index on user_id for fast account lookups by user
CREATE INDEX IF NOT EXISTS idx_accounts_user_id ON accounts(user_id);

-- Transaction type enum
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'transaction_type') THEN
        CREATE TYPE transaction_type AS ENUM ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER_IN', 'TRANSFER_OUT');
    END IF;
END$$;

-- Transactions table: immutable audit log of all financial operations
-- Never update or delete transaction records - this is the financial audit trail
CREATE TABLE IF NOT EXISTS transactions (
    id           BIGSERIAL PRIMARY KEY,
    account_id   BIGINT NOT NULL REFERENCES accounts(id),  -- The account this transaction belongs to
    type         VARCHAR(20) NOT NULL,                     -- DEPOSIT, WITHDRAWAL, TRANSFER_IN, TRANSFER_OUT
    amount       DECIMAL(15, 2) NOT NULL,                  -- Always positive; type indicates direction
    description  VARCHAR(255),                             -- Optional: e.g., "Transfer to ACC123456"
    created_at   TIMESTAMP NOT NULL DEFAULT NOW()          -- When the transaction occurred
);

-- Index for querying transaction history per account
CREATE INDEX IF NOT EXISTS idx_transactions_account_id ON transactions(account_id);

-- Index for sorting by date (most common query pattern)
CREATE INDEX IF NOT EXISTS idx_transactions_created_at ON transactions(created_at DESC);
