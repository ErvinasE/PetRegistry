package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Role;

// token: send it back in every later request as the header  Authorization: Bearer <token>
// companyId: the company of a company manager (null for the other roles, or an independent caretaker)
public record LoginResponse(Integer id, Role role, String fullName, Integer companyId,
                            String token, long expiresInHours) {
}
