package com.banking.userservice.exception;

/**
 * Thrown when attempting to create a resource that already exists
 * (e.g., registering with an email that's already in use).
 * Maps to HTTP 409 Conflict in the GlobalExceptionHandler.
 */
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
