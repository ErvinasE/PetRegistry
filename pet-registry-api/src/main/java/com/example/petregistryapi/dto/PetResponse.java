package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Pet;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.Species;

import java.math.BigDecimal;
import java.time.LocalDate;

// The owner is shown as id + name, never as a nested object.
public record PetResponse(Integer id, Integer ownerId, String ownerName, String name, Species species,
                          PetSize size, LocalDate birthDate, BigDecimal weightKg, String notes,
                          String photoPath) {

    public static PetResponse from(Pet p) {
        return new PetResponse(p.getId(), p.getOwner().getId(), p.getOwner().getFullName(), p.getName(),
                p.getSpecies(), p.getSize(), p.getBirthDate(), p.getWeightKg(), p.getNotes(), p.getPhotoPath());
    }
}
