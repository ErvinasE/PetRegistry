package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.entity.Review;
import com.example.petregistryapi.entity.User;

import java.time.LocalDateTime;

// The target is shown as an id + a name: targetUserId or targetCompanyId is filled, the other is null.
public record ReviewResponse(Integer id, Integer reservationId, Integer authorId, String authorName,
                             Integer targetUserId, Integer targetCompanyId, String targetName,
                             int rating, Integer petBehaviorRating, String comment, boolean active,
                             LocalDateTime createdAt) {

    public static ReviewResponse from(Review r) {
        User targetUser = r.getTargetUser();
        Company targetCompany = r.getTargetCompany();
        return new ReviewResponse(r.getId(), r.getReservation().getId(), r.getAuthor().getId(),
                r.getAuthor().getFullName(),
                targetUser == null ? null : targetUser.getId(),
                targetCompany == null ? null : targetCompany.getId(),
                targetUser != null ? targetUser.getFullName() : targetCompany == null ? null : targetCompany.getName(),
                r.getRating(), r.getPetBehaviorRating(), r.getComment(), r.isActive(), r.getCreatedAt());
    }
}
