package com.example.petregistryapi.exception;

// No valid login token, or a wrong password. Becomes 401.
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
