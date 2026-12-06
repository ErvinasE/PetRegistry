package com.example.petregistryapi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// active: missing = active on create, unchanged on update.
public record CompanyRequest(
        @NotBlank(message = "Įveskite įmonės pavadinimą")
        @Size(max = 120, message = "Ne daugiau kaip 120 simbolių")
        String name,
        @NotBlank(message = "Įveskite įmonės kodą")
        @Pattern(regexp = "^$|\\d{9}", message = "Įmonės kodas turi būti 9 skaitmenys")
        String companyCode,
        @NotBlank(message = "Įveskite miestą")
        @Size(max = 80, message = "Ne daugiau kaip 80 simbolių")
        String city,
        @Size(max = 200, message = "Ne daugiau kaip 200 simbolių")
        String address,
        Boolean active) {
}
