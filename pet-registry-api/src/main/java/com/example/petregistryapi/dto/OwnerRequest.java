package com.example.petregistryapi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// What the client sends (JSON -> this record). "^$|..." allows empty, so only @NotBlank reports an empty value.
public record OwnerRequest(
        @NotBlank(message = "Įveskite prisijungimo vardą")
        @Pattern(regexp = "^$|[A-Za-z0-9_]{3,30}", message = "Prisijungimo vardas: 3–30 simbolių, tik raidės, skaitmenys ir _")
        String username,

        String password,                // checked in the service: create and update differ

        @NotBlank(message = "Įveskite el. paštą")
        @Pattern(regexp = "^$|[^@\\s]+@[^@\\s]+\\.[^@\\s]+", message = "Neteisingas el. pašto formatas")
        @Size(max = 120, message = "Ne daugiau kaip 120 simbolių")
        String email,

        @NotBlank(message = "Įveskite vardą")
        @Size(max = 60, message = "Ne daugiau kaip 60 simbolių")
        String firstName,

        @NotBlank(message = "Įveskite pavardę")
        @Size(max = 60, message = "Ne daugiau kaip 60 simbolių")
        String lastName,

        @Pattern(regexp = "^$|\\+370\\d{8}", message = "Telefonas turi būti +370 ir 8 skaitmenys")
        String phone,

        @Size(max = 200, message = "Ne daugiau kaip 200 simbolių")
        String address) {
}
