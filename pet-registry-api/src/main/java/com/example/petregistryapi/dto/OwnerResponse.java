package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.PetOwner;

import java.time.LocalDateTime;

// What the server sends back. There is no passwordHash here, so it can never leak.
public record OwnerResponse(Integer id, String username, String email, String firstName,
                            String lastName, String phone, String address, boolean blocked,
                            LocalDateTime createdAt) {

    public static OwnerResponse from(PetOwner o) {
        return new OwnerResponse(o.getId(), o.getUsername(), o.getEmail(), o.getFirstName(),
                o.getLastName(), o.getPhone(), o.getAddress(), o.isBlocked(), o.getCreatedAt());
    }
}
