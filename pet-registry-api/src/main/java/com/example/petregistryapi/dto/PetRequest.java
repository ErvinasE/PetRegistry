package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.Species;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

// ownerId: only used by an administrator (POST /api/pets, or to move a pet to another owner).
// For an owner the pet always belongs to him.
public record PetRequest(
        Integer ownerId,
        @NotBlank(message = "Įveskite gyvūno vardą")
        @Size(max = 60, message = "Ne daugiau kaip 60 simbolių")
        String name,
        @NotNull(message = "Pasirinkite rūšį")
        Species species,
        @NotNull(message = "Pasirinkite dydį")
        PetSize size,
        @PastOrPresent(message = "Gimimo data negali būti ateityje")
        LocalDate birthDate,
        @NotNull(message = "Įveskite svorį")
        @Positive(message = "Svoris turi būti daugiau nei 0 kg")
        @DecimalMax(value = "200", message = "Svoris turi būti ne daugiau kaip 200 kg")
        @Digits(integer = 3, fraction = 2, message = "Svoris: ne daugiau kaip 2 skaitmenys po kablelio")
        BigDecimal weightKg,
        String notes) {
}
