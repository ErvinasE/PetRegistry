package com.example.petregistryapi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// Give exactly one target: targetUserId (the caretaker or the owner) or targetCompanyId (the company).
// authorId: only used by an administrator (writing the review for one of the two people of the reservation).
// petBehaviorRating: a caretaker must give it; an owner does not rate his own pet.
public record ReviewRequest(
        Integer authorId,
        Integer targetUserId,
        Integer targetCompanyId,
        @NotNull(message = "Įveskite įvertinimą")
        @Min(value = 1, message = "Įvertinimas turi būti nuo 1 iki 5")
        @Max(value = 5, message = "Įvertinimas turi būti nuo 1 iki 5")
        Integer rating,
        @Min(value = 1, message = "Gyvūno elgesio įvertinimas turi būti nuo 1 iki 5")
        @Max(value = 5, message = "Gyvūno elgesio įvertinimas turi būti nuo 1 iki 5")
        Integer petBehaviorRating,
        String comment) {
}
