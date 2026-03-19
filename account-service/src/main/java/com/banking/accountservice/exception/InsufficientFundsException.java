package com.banking.accountservice.exception;

/**
 * Thrown when a withdrawal or transfer is attempted with insufficient balance.
 * Maps to HTTP 422 Unprocessable Entity (business rule violation).
 */
public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(String message) {
        super(message);
    }
}
