package com.example.petregistryapi.exception;

import java.util.Map;

// The sent data is wrong. Holds field name -> message. Becomes 400.
public class InvalidInputException extends RuntimeException {

    private final Map<String, String> errors;

    public InvalidInputException(Map<String, String> errors) {
        super("Neteisingi duomenys");
        this.errors = errors;
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
