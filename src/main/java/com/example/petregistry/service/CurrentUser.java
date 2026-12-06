package com.example.petregistry.service;

import com.example.petregistry.model.CompanyManager;
import com.example.petregistry.model.Role;
import com.example.petregistry.model.User;

/**
 * Who is logged in to the desktop app right now. One window = one user, so a static holder is enough
 * (like the "current user" of a desktop program; a web server would keep one per request instead).
 * The services ask it "may this user do this?" and "which company's data may he see?".
 */
public final class CurrentUser {

    private static User user;

    private CurrentUser() {
    }

    public static void set(User loggedIn) {
        user = loggedIn;
    }

    public static void clear() {
        user = null;
    }

    public static User get() {
        return user;
    }

    public static boolean isAdmin() {
        return user != null && user.getRole() == Role.ADMIN;
    }

    public static boolean isManager() {
        return user != null && user.getRole() == Role.COMPANY_MANAGER;
    }

    /**
     * The id of the only company this user may see and change, or null = no limit (an administrator).
     * A manager always has a company (the login refuses a manager without one).
     */
    public static Integer scopeCompanyId() {
        if (user instanceof CompanyManager manager && manager.getCompany() != null) {
            return manager.getCompany().getId();
        }
        return null;
    }

    /** The company the user is limited to, for the forms. */
    public static com.example.petregistry.model.Company scopeCompany() {
        return user instanceof CompanyManager manager ? manager.getCompany() : null;
    }

    // ----------------------------------------------------------------- rules for the services

    /** Refuses everybody except the administrator. */
    public static void requireAdmin() {
        if (isManager()) {
            throw new BusinessRuleException("Šį veiksmą gali atlikti tik administratorius");
        }
    }

    /** A manager may only work with his own company. An administrator may work with all. */
    public static void requireCompany(com.example.petregistry.model.Company company) {
        Integer allowed = scopeCompanyId();
        if (allowed != null && (company == null || company.getId() != allowed)) {
            throw new BusinessRuleException("Galite tvarkyti tik savo įmonės duomenis");
        }
    }
}
