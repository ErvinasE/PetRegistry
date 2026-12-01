package com.example.petregistryapi.service;

import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.repository.UserRepository;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

// Rules shared by owners and caretakers (both are users).
@Component
public class UserRules {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;

    public UserRules(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // Returns field -> message. id is null when creating.
    public Map<String, String> check(Integer id, String username, String email, String password) {
        Map<String, String> errors = new LinkedHashMap<>();
        boolean creating = id == null;

        if (creating ? userRepository.existsByUsername(username)
                     : userRepository.existsByUsernameAndIdNot(username, id)) {
            errors.put("username", "Toks prisijungimo vardas jau užimtas");
        }
        if (creating ? userRepository.existsByEmail(email)
                     : userRepository.existsByEmailAndIdNot(email, id)) {
            errors.put("email", "Toks el. paštas jau naudojamas");
        }
        // On update a blank password means "keep the old one", so there is nothing to check.
        if ((creating || !isBlank(password)) && (password == null || password.length() < MIN_PASSWORD_LENGTH)) {
            errors.put("password", "Slaptažodis turi būti bent " + MIN_PASSWORD_LENGTH + " simbolių");
        }
        return errors;
    }

    // Copies the shared fields from the request to the entity.
    public void apply(User user, String username, String password, String email,
                      String firstName, String lastName, String phone) {
        user.setUsername(username);
        user.setEmail(email);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setPhone(blankToNull(phone));
        if (!isBlank(password)) {
            // Only the BCrypt hash is stored, never the password itself.
            user.setPasswordHash(BCrypt.hashpw(password, BCrypt.gensalt()));
        }
    }

    public static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    public static String blankToNull(String text) {
        return isBlank(text) ? null : text;
    }
}
