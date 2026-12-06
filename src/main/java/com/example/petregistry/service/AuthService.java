package com.example.petregistry.service;

import com.example.petregistry.model.CompanyManager;
import com.example.petregistry.model.Role;
import com.example.petregistry.model.User;
import com.example.petregistry.repo.Repositories;

/** The login of the desktop app. */
public class AuthService {

    /**
     * Checks the username and password against the users of the current storage (memory or database).
     * The same message for "no such user" and "wrong password": it does not tell a stranger which names exist.
     * Only administrators and company managers work in this program (owners and caretakers use the phone app).
     *
     * @throws BusinessRuleException with a message for the login window
     */
    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new BusinessRuleException("Įveskite vartotojo vardą ir slaptažodį");
        }
        User user = Repositories.users().findByUsername(username.trim()).orElse(null);
        if (user == null || !user.checkPassword(password)) {
            throw new BusinessRuleException("Neteisingas vartotojo vardas arba slaptažodis");
        }
        if (user.isBlocked()) {
            throw new BusinessRuleException("Ši paskyra užblokuota");
        }
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.COMPANY_MANAGER) {
            throw new BusinessRuleException("Šioje programoje dirba tik administratoriai ir įmonių vadybininkai");
        }
        if (user instanceof CompanyManager manager && manager.getCompany() == null) {
            throw new BusinessRuleException("Vadybininkui nepriskirta įmonė. Kreipkitės į administratorių");
        }
        CurrentUser.set(user);
        return user;
    }

    public void logout() {
        CurrentUser.clear();
    }
}
