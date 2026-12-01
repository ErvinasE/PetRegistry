package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.Species;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

// No owner here: the owner comes from the URL.
public record PetRequest(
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
