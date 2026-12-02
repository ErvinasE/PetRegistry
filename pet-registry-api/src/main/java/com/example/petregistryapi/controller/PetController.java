package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.PetRequest;
import com.example.petregistryapi.dto.PetResponse;
import com.example.petregistryapi.entity.Species;
import com.example.petregistryapi.service.PetService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api")
public class PetController {

    private final PetService petService;

    public PetController(PetService petService) {
        this.petService = petService;
    }

    // All pets, for admins only
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/pets")
    public List<PetResponse> listAll() {
        return petService.findAll();
    }

    // Nested path: the pets OF one owner
    @PreAuthorize("hasRole('ADMIN') or @access.isSelf(authentication, #ownerId)")
    @GetMapping("/owners/{ownerId}/pets")
    public List<PetResponse> list(@PathVariable int ownerId,
                                  @RequestParam(required = false) Species species) {
        return petService.findByOwner(ownerId, species);
    }

    @PreAuthorize("hasRole('ADMIN') or @access.isSelf(authentication, #ownerId)")
    @PostMapping("/owners/{ownerId}/pets")
    public ResponseEntity<PetResponse> create(@PathVariable int ownerId, @Valid @RequestBody PetRequest body) {
        PetResponse created = petService.create(ownerId, body);
        return ResponseEntity.created(URI.create("/api/pets/" + created.id())).body(created);
    }

    // A pet has its own id, so one pet doesn't need the owner in the path
    @PreAuthorize("hasRole('ADMIN') or @access.ownsPet(authentication, #id)")
    @GetMapping("/pets/{id}")
    public PetResponse get(@PathVariable int id) {
        return petService.get(id);
    }

    @PreAuthorize("hasRole('ADMIN') or @access.ownsPet(authentication, #id)")
    @PutMapping("/pets/{id}")
    public PetResponse update(@PathVariable int id, @Valid @RequestBody PetRequest body) {
        return petService.update(id, body);
    }

    @PreAuthorize("hasRole('ADMIN') or @access.ownsPet(authentication, #id)")
    @DeleteMapping("/pets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int id) {
        petService.delete(id);
    }
}
