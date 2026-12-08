package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.ServiceLocation;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.Species;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Set;

// companyId: an administrator must give it; a company manager's service always goes to his own company.
// No status here: new services are ACTIVE; use the "availability" endpoint or DELETE to change it.
public record ServiceRequest(
        Integer companyId,
        @NotBlank(message = "Įveskite pavadinimą")
        @Size(max = 120, message = "Ne daugiau kaip 120 simbolių")
        String title,
        String description,
        @NotNull(message = "Pasirinkite paslaugos tipą")
        ServiceType type,
        @NotNull(message = "Įveskite kainą")
        @DecimalMin(value = "0", message = "Kaina turi būti nuo 0 iki 10 000")
        @DecimalMax(value = "10000", message = "Kaina turi būti nuo 0 iki 10 000")
        BigDecimal price,
        // checked in the service: 15–1440 and a multiple of 15 (the same rule as the desktop app)
        @NotNull(message = "Įveskite trukmę")
        Integer durationMinutes,
        @NotNull(message = "Pasirinkite vietą")
        ServiceLocation location,
        @NotEmpty(message = "Pasirinkite bent vieną gyvūno rūšį")
        Set<Species> allowedSpecies,
        @NotEmpty(message = "Pasirinkite bent vieną dydį")
        Set<PetSize> allowedSizes,
        // the caretakers assigned to the service (requirement 7). Empty = any caretaker of the company.
        // Left out (null): a new service gets none, an edited one keeps the ones it has.
        Set<Integer> caretakerIds) {
}
