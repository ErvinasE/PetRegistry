package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.LoginRequest;
import com.example.petregistryapi.dto.LoginResponse;
import com.example.petregistryapi.dto.OwnerRequest;
import com.example.petregistryapi.dto.OwnerResponse;
import com.example.petregistryapi.dto.UserResponse;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.AuthService;
import com.example.petregistryapi.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    // Public. POST, so the password travels in the body and not in the URL.
    // The answer has a token: send it in every later request as  Authorization: Bearer <token>
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest body) {
        return authService.login(body);
    }

    // Public. Creates a PET_OWNER account. The other roles are created by an administrator (POST /api/users).
    @PostMapping("/register")
    public ResponseEntity<OwnerResponse> register(@Valid @RequestBody OwnerRequest body) {
        OwnerResponse created = authService.register(body);
        return ResponseEntity.created(URI.create("/api/owners/" + created.id())).body(created);
    }

    // The profile of the user who owns the token. "actor" is filled by AuthUserResolver, not by the client.
    @GetMapping("/me")
    public UserResponse me(AuthUser actor) {
        return userService.me(actor);
    }
}
