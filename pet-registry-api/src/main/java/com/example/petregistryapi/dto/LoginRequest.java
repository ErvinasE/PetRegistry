package com.example.petregistryapi.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Įveskite prisijungimo vardą") String username,
        @NotBlank(message = "Įveskite slaptažodį") String password) {
}
