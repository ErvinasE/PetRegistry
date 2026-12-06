package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.UserRequest;
import com.example.petregistryapi.dto.UserResponse;
import com.example.petregistryapi.entity.Role;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

// All four roles in one place (the desktop "Users" tab). Administrator only, except reading yourself.
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserResponse> list(AuthUser actor,
                                   @RequestParam(required = false) String search,
                                   @RequestParam(required = false) Role role,
                                   @RequestParam(required = false) Boolean blocked) {
        return userService.search(actor, search, role, blocked);
    }

    @GetMapping("/{id}")
    public UserResponse get(AuthUser actor, @PathVariable int id) {
        return userService.get(actor, id);
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(AuthUser actor, @Valid @RequestBody UserRequest body) {
        UserResponse created = userService.create(actor, body);
        return ResponseEntity.created(URI.create("/api/users/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public UserResponse update(AuthUser actor, @PathVariable int id, @Valid @RequestBody UserRequest body) {
        return userService.update(actor, id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(AuthUser actor, @PathVariable int id) {
        userService.delete(actor, id);
    }

    // Block or unblock: PATCH /api/users/7/blocked?value=true
    @PatchMapping("/{id}/blocked")
    public UserResponse setBlocked(AuthUser actor, @PathVariable int id, @RequestParam boolean value) {
        return userService.setBlocked(actor, id, value);
    }
}
