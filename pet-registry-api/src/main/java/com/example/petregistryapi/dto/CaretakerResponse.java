package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Company;

import java.time.LocalDateTime;

// username, email and phone are private: they are filled only for an administrator, the caretaker himself
// and the manager of his company. For everybody else they are null (requirement 3: a user sees only what he needs).
public record CaretakerResponse(Integer id, String username, String email, String firstName, String lastName,
                                String phone, String bio, Integer experienceYears, Integer companyId,
                                String companyName, boolean blocked, LocalDateTime createdAt,
                                double averageRating, int maxConcurrentAnimals) {

    // The full answer (contact data included)
    public static CaretakerResponse from(Caretaker c, double averageRating) {
        return build(c, averageRating, true);
    }

    // The public answer: no username, e-mail or phone
    public static CaretakerResponse publicView(Caretaker c, double averageRating) {
        return build(c, averageRating, false);
    }

    private static CaretakerResponse build(Caretaker c, double averageRating, boolean full) {
        Company company = c.getCompany();       // null for an independent caretaker
        return new CaretakerResponse(c.getId(),
                full ? c.getUsername() : null, full ? c.getEmail() : null,
                c.getFirstName(), c.getLastName(), full ? c.getPhone() : null,
                c.getBio(), c.getExperienceYears(),
                company == null ? null : company.getId(),
                company == null ? null : company.getName(),
                c.isBlocked(), c.getCreatedAt(), averageRating, c.getMaxAnimals());
    }
}
