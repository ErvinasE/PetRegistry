package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Role;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Admin only: one request shape for all four roles (like the desktop "Users" form).
// role is needed on create; on update it must be missing or equal to the user's role (a role can't be changed).
// Only the fields of that role are used: address (PET_OWNER), bio + experienceYears + companyId (CARETAKER),
// companyId (COMPANY_MANAGER, required).
public record UserRequest(
        Role role,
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
        String address,
        String bio,
        @Min(value = 0, message = "Patirtis negali būti neigiama")
        @Max(value = 60, message = "Patirtis ne daugiau kaip 60 metų")
        Integer experienceYears,
        Integer companyId) {
}
