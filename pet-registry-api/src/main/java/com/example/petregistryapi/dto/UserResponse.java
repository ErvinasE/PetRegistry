package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.User;

// What GET /api/users shows. No password hash here.
public record UserResponse(Integer id, String role, String username, String fullName) {

    public static UserResponse from(User u, String role) {
        return new UserResponse(u.getId(), role, u.getUsername(), u.getFullName());
    }
}
