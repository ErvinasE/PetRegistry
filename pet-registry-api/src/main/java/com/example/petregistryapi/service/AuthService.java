package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.LoginRequest;
import com.example.petregistryapi.dto.LoginResponse;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.PetOwner;
import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.repository.UserRepository;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

// Only tells the client who it is. Endpoints are protected by security/SecurityConfig.
@Service
public class AuthService {

    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username()).orElse(null);

        // Same message for both cases, so nobody can find out which usernames exist.
        if (user == null || !BCrypt.checkpw(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Neteisingas prisijungimo vardas arba slaptažodis");
        }
        if (user.isBlocked()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Naudotojas užblokuotas");
        }

        String role;
        if (user instanceof PetOwner) {
            role = "PET_OWNER";
        } else if (user instanceof Caretaker) {
            role = "CARETAKER";
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Naudokite kompiuterio programą");
        }
        return new LoginResponse(user.getId(), role, user.getFullName());
    }
}
