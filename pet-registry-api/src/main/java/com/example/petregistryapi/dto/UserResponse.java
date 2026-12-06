package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.entity.CompanyManager;
import com.example.petregistryapi.entity.PetOwner;
import com.example.petregistryapi.entity.Role;
import com.example.petregistryapi.entity.User;

import java.time.LocalDateTime;

// Any user, whatever the role. The fields of other roles are null.
// averageRating is 0 for roles that cannot be rated (ADMIN, COMPANY_MANAGER).
public record UserResponse(Integer id, Role role, String username, String email, String firstName, String lastName,
                           String phone, boolean blocked, LocalDateTime createdAt, String address, String bio,
                           Integer experienceYears, Integer companyId, String companyName, double averageRating) {

    public static UserResponse from(User u, double averageRating) {
        String address = null;
        String bio = null;
        Integer experience = null;
        Company company = null;
        if (u instanceof PetOwner owner) {
            address = owner.getAddress();
        } else if (u instanceof Caretaker caretaker) {
            bio = caretaker.getBio();
            experience = caretaker.getExperienceYears();
            company = caretaker.getCompany();
        } else if (u instanceof CompanyManager manager) {
            company = manager.getCompany();
        }
        return new UserResponse(u.getId(), u.getRole(), u.getUsername(), u.getEmail(), u.getFirstName(),
                u.getLastName(), u.getPhone(), u.isBlocked(), u.getCreatedAt(), address, bio, experience,
                company == null ? null : company.getId(),
                company == null ? null : company.getName(),
                averageRating);
    }
}
