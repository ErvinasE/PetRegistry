package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.LoginRequest;
import com.example.petregistryapi.dto.LoginResponse;
import com.example.petregistryapi.dto.OwnerRequest;
import com.example.petregistryapi.dto.OwnerResponse;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.entity.CompanyManager;
import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.UnauthorizedException;
import com.example.petregistryapi.repository.UserRepository;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.security.TokenService;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Login (all four roles), the check of a token on every request, and owner self-registration.
@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final OwnerService ownerService;

    public AuthService(UserRepository userRepository, TokenService tokenService, OwnerService ownerService) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.ownerService = ownerService;
    }

    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username()).orElse(null);
        // Same message for both cases, so nobody can find out which usernames exist.
        if (user == null || !BCrypt.checkpw(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Neteisingas prisijungimo vardas arba slaptažodis");
        }
        if (user.isBlocked()) {
            throw new ForbiddenException("Naudotojas užblokuotas");
        }
        return new LoginResponse(user.getId(), user.getRole(), user.getFullName(), companyIdOf(user),
                tokenService.issue(user.getId()), tokenService.getHours());
    }

    // Called by AuthInterceptor before every request. The user is read from the database EVERY time,
    // so a user who was blocked or deleted after logging in is refused at once, and a changed role counts at once.
    public AuthUser authenticate(String token) {
        int userId = tokenService.verify(token)
                .orElseThrow(() -> new UnauthorizedException("Neteisingas arba pasibaigęs prisijungimas"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Naudotojas nebeegzistuoja"));
        if (user.isBlocked()) {
            throw new ForbiddenException("Naudotojas užblokuotas");
        }
        return new AuthUser(user.getId(), user.getRole(), companyIdOf(user));
    }

    // Anybody can create an account, but only as a pet owner. Other roles are created by an administrator.
    @Transactional
    public OwnerResponse register(OwnerRequest request) {
        return ownerService.register(request);
    }

    private static Integer companyIdOf(User user) {
        Company company = null;
        if (user instanceof CompanyManager manager) {
            company = manager.getCompany();
        } else if (user instanceof Caretaker caretaker) {
            company = caretaker.getCompany();
        }
        return company == null ? null : company.getId();
    }
}
