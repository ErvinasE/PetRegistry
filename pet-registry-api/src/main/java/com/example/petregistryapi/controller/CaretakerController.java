package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.CaretakerRequest;
import com.example.petregistryapi.dto.CaretakerResponse;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.CaretakerService;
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

@RestController
@RequestMapping("/api/caretakers")
public class CaretakerController {

    private final CaretakerService caretakerService;

    public CaretakerController(CaretakerService caretakerService) {
        this.caretakerService = caretakerService;
    }

    @GetMapping
    public List<CaretakerResponse> list(AuthUser actor, @RequestParam(required = false) String search,
                                        @RequestParam(required = false) Integer companyId) {
        return caretakerService.search(actor, search, companyId);
    }

    @GetMapping("/{id}")
    public CaretakerResponse get(AuthUser actor, @PathVariable int id) {
        return caretakerService.get(actor, id);
    }

    @PostMapping
    public ResponseEntity<CaretakerResponse> create(AuthUser actor, @Valid @RequestBody CaretakerRequest body) {
        CaretakerResponse created = caretakerService.create(actor, body);
        return ResponseEntity.created(URI.create("/api/caretakers/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public CaretakerResponse update(AuthUser actor, @PathVariable int id, @Valid @RequestBody CaretakerRequest body) {
        return caretakerService.update(actor, id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(AuthUser actor, @PathVariable int id) {
        caretakerService.delete(actor, id);
    }
}
