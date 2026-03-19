package com.banking.userservice.exception;

/**
 * Thrown when a requested resource (e.g., user by ID) does not exist.
 * Maps to HTTP 404 Not Found in the GlobalExceptionHandler.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
