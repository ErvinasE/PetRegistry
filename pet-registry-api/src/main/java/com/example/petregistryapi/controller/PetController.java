package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.PetRequest;
import com.example.petregistryapi.dto.PetResponse;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.Species;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.PetService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class PetController {

    private final PetService petService;

    public PetController(PetService petService) {
        this.petService = petService;
    }

    // All filters of the desktop Pets tab. Each role sees only its own part (see PetService).
    @GetMapping("/pets")
    public List<PetResponse> search(AuthUser actor,
                                    @RequestParam(required = false) String name,
                                    @RequestParam(required = false) Species species,
                                    @RequestParam(required = false) Integer ownerId,
                                    @RequestParam(required = false) PetSize size,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bornFrom,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bornTo,
                                    @RequestParam(required = false) BigDecimal minWeight,
                                    @RequestParam(required = false) BigDecimal maxWeight) {
        return petService.search(actor, name, species, ownerId, size, bornFrom, bornTo, minWeight, maxWeight);
    }

    // Nested path: the pets OF one owner
    @GetMapping("/owners/{ownerId}/pets")
    public List<PetResponse> list(AuthUser actor, @PathVariable int ownerId,
                                  @RequestParam(required = false) Species species) {
        return petService.findByOwner(actor, ownerId, species);
    }

    @PostMapping("/owners/{ownerId}/pets")
    public ResponseEntity<PetResponse> create(AuthUser actor, @PathVariable int ownerId,
                                              @Valid @RequestBody PetRequest body) {
        PetResponse created = petService.create(actor, ownerId, body);
        return ResponseEntity.created(URI.create("/api/pets/" + created.id())).body(created);
    }

    // The owner comes from the token (an owner) or from "ownerId" in the body (an administrator)
    @PostMapping("/pets")
    public ResponseEntity<PetResponse> create(AuthUser actor, @Valid @RequestBody PetRequest body) {
        PetResponse created = petService.create(actor, null, body);
        return ResponseEntity.created(URI.create("/api/pets/" + created.id())).body(created);
    }

    // A pet has its own id, so one pet doesn't need the owner in the path
    @GetMapping("/pets/{id}")
    public PetResponse get(AuthUser actor, @PathVariable int id) {
        return petService.get(actor, id);
    }

    @PutMapping("/pets/{id}")
    public PetResponse update(AuthUser actor, @PathVariable int id, @Valid @RequestBody PetRequest body) {
        return petService.update(actor, id, body);
    }

    @DeleteMapping("/pets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(AuthUser actor, @PathVariable int id) {
        petService.delete(actor, id);
    }
}
