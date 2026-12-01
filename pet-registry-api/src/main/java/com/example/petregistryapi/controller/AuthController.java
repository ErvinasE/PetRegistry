package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.LoginRequest;
import com.example.petregistryapi.dto.LoginResponse;
import com.example.petregistryapi.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // POST, so the password travels in the body and not in the URL
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest body) {
        return authService.login(body);
    }
}
