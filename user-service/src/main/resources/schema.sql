-- ============================================================
-- User Service Database Schema
-- Creates the 'users' table if it doesn't exist.
-- This script runs on startup (spring.sql.init.mode=always)
-- ============================================================

-- Create ENUM type for user roles (customer or admin)
-- Using DO block to avoid error if type already exists
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'user_role') THEN
        CREATE TYPE user_role AS ENUM ('CUSTOMER', 'ADMIN');
    END IF;
END$$;

-- Users table: stores all registered banking customers and admins
CREATE TABLE IF NOT EXISTS users (
    id           BIGSERIAL PRIMARY KEY,                    -- Auto-incrementing surrogate key
    name         VARCHAR(100) NOT NULL,                    -- Full name of the user
    email        VARCHAR(150) NOT NULL UNIQUE,             -- Unique email used for login
    password     VARCHAR(255) NOT NULL,                    -- BCrypt-hashed password
    account_number VARCHAR(20) NOT NULL UNIQUE,            -- Bank account number (system-generated)
    role         VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',  -- Role: CUSTOMER or ADMIN
    created_at   TIMESTAMP NOT NULL DEFAULT NOW()          -- Record creation timestamp
);

-- Index on email for fast login lookups
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);

-- Index on account_number for fast account lookups
CREATE INDEX IF NOT EXISTS idx_users_account_number ON users(account_number);
