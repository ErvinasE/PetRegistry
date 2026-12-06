package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Company;

import java.time.LocalDateTime;

public record CaretakerResponse(Integer id, String username, String email, String firstName, String lastName,
                                String phone, String bio, Integer experienceYears, Integer companyId,
                                String companyName, boolean blocked, LocalDateTime createdAt,
                                double averageRating) {

    public static CaretakerResponse from(Caretaker c, double averageRating) {
        Company company = c.getCompany();       // null for an independent caretaker
        return new CaretakerResponse(c.getId(), c.getUsername(), c.getEmail(), c.getFirstName(), c.getLastName(),
                c.getPhone(), c.getBio(), c.getExperienceYears(),
                company == null ? null : company.getId(),
                company == null ? null : company.getName(),
                c.isBlocked(), c.getCreatedAt(), averageRating);
    }
}
