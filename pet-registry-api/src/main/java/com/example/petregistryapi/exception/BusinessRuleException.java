package com.example.petregistryapi.exception;

// A business rule refuses the action. Becomes 409.
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
