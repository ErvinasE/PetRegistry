package com.example.petregistryapi.security;

import com.example.petregistryapi.entity.Role;
import com.example.petregistryapi.exception.ForbiddenException;

import java.util.Arrays;

// Who is calling. Built for every request from the token + the users table, then passed to the services.
// companyId: the company of a COMPANY_MANAGER (or of a CARETAKER who has one); otherwise null.
public record AuthUser(int id, Role role, Integer companyId) {

    public boolean is(Role other) {
        return role == other;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    // Is this user the manager of that company?
    public boolean managesCompany(Integer otherCompanyId) {
        return role == Role.COMPANY_MANAGER && companyId != null && companyId.equals(otherCompanyId);
    }

    public void requireAdmin() {
        if (!isAdmin()) {
            throw new ForbiddenException("Tik administratorius gali atlikti šį veiksmą");
        }
    }

    public void requireAnyOf(Role... allowed) {
        if (!Arrays.asList(allowed).contains(role)) {
            throw new ForbiddenException("Jūsų rolė (" + role + ") negali atlikti šio veiksmo");
        }
    }

    // Admin, or the same person as that user id.
    public void requireAdminOrSelf(int userId) {
        if (!isAdmin() && id != userId) {
            throw new ForbiddenException("Galite tvarkyti tik savo duomenis");
        }
    }
}
