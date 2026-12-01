package com.example.petregistryapi.dto;

// The Android app keeps the id and the role.
public record LoginResponse(Integer id, String role, String fullName) {
}
