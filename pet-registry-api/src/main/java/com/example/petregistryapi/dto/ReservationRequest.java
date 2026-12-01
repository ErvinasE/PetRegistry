package com.example.petregistryapi.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

// No price, end time or status here: the server decides those.
public record ReservationRequest(
        @NotNull(message = "Pasirinkite gyvūną") Integer petId,
        @NotNull(message = "Pasirinkite paslaugą") Integer serviceId,
        Integer caretakerId,        // optional
        @NotNull(message = "Pasirinkite pradžios laiką")
        @Future(message = "Pradžia turi būti ateityje")
        LocalDateTime start) {
}
