package com.example.petregistryapi.exception;

// No object with that id. Becomes 404.
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
