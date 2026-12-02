package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.CaretakerRequest;
import com.example.petregistryapi.dto.CaretakerResponse;
import com.example.petregistryapi.service.CaretakerService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/caretakers")
public class CaretakerController {

    private final CaretakerService caretakerService;

    public CaretakerController(CaretakerService caretakerService) {
        this.caretakerService = caretakerService;
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public List<CaretakerResponse> list(@RequestParam(required = false) String search,
                                        @RequestParam(required = false) Integer companyId) {
        return caretakerService.search(search, companyId);
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public CaretakerResponse get(@PathVariable int id) {
        return caretakerService.get(id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<CaretakerResponse> create(@Valid @RequestBody CaretakerRequest body) {
        CaretakerResponse created = caretakerService.create(body);
        return ResponseEntity.created(URI.create("/api/caretakers/" + created.id())).body(created);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public CaretakerResponse update(@PathVariable int id, @Valid @RequestBody CaretakerRequest body) {
        return caretakerService.update(id, body);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int id) {
        caretakerService.delete(id);
    }
}
