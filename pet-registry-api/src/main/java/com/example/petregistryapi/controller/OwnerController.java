package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.OwnerRequest;
import com.example.petregistryapi.dto.OwnerResponse;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.OwnerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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

// "AuthUser actor" is not sent by the client: Spring fills it from the login token.
@RestController
@RequestMapping("/api/owners")
public class OwnerController {

    private final OwnerService ownerService;

    public OwnerController(OwnerService ownerService) {
        this.ownerService = ownerService;
    }

    // @RequestParam: values after "?" in the URL
    @GetMapping
    public List<OwnerResponse> list(AuthUser actor,
                                    @RequestParam(required = false) String search,
                                    @RequestParam(required = false) Boolean blocked) {
        return ownerService.search(actor, search, blocked);
    }

    // @PathVariable: a part of the URL path
    @GetMapping("/{id}")
    public OwnerResponse get(AuthUser actor, @PathVariable int id) {
        return ownerService.get(actor, id);
    }

    // @RequestBody: the JSON sent with the request. @Valid runs the checks written on the record.
    @PostMapping
    public ResponseEntity<OwnerResponse> create(AuthUser actor, @Valid @RequestBody OwnerRequest body) {
        OwnerResponse created = ownerService.create(actor, body);
        return ResponseEntity.created(URI.create("/api/owners/" + created.id())).body(created);   // 201
    }

    @PutMapping("/{id}")
    public OwnerResponse update(AuthUser actor, @PathVariable int id, @Valid @RequestBody OwnerRequest body) {
        return ownerService.update(actor, id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)      // 204
    public void delete(AuthUser actor, @PathVariable int id) {
        ownerService.delete(actor, id);
    }
}
