package com.example.petregistryapi.exception;

// You are logged in, but your role may not do this. Becomes 403.
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
