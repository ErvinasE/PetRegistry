package com.example.petregistryapi.security;

import com.example.petregistryapi.exception.UnauthorizedException;
import com.example.petregistryapi.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

// Runs BEFORE every controller method under /api (see WebConfig). No good token -> 401, the controller never runs.
// Like a middleware in Express.
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATTRIBUTE = "authUser";

    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new UnauthorizedException("Reikia prisijungti: siųskite antraštę Authorization: Bearer <token>");
        }
        request.setAttribute(ATTRIBUTE, authService.authenticate(header.substring(7).trim()));
        return true;
    }
}
