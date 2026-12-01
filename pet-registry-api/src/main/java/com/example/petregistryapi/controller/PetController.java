package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.PetRequest;
import com.example.petregistryapi.dto.PetResponse;
import com.example.petregistryapi.entity.Species;
import com.example.petregistryapi.service.PetService;
import jakarta.validation.Valid;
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

    // Nested path: the pets OF one owner
    @GetMapping("/owners/{ownerId}/pets")
    public List<PetResponse> list(@PathVariable int ownerId,
                                  @RequestParam(required = false) Species species) {
        return petService.findByOwner(ownerId, species);
    }

    @PostMapping("/owners/{ownerId}/pets")
    public ResponseEntity<PetResponse> create(@PathVariable int ownerId, @Valid @RequestBody PetRequest body) {
        PetResponse created = petService.create(ownerId, body);
        return ResponseEntity.created(URI.create("/api/pets/" + created.id())).body(created);
    }

    // A pet has its own id, so one pet doesn't need the owner in the path
    @GetMapping("/pets/{id}")
    public PetResponse get(@PathVariable int id) {
        return petService.get(id);
    }

    @PutMapping("/pets/{id}")
    public PetResponse update(@PathVariable int id, @Valid @RequestBody PetRequest body) {
        return petService.update(id, body);
    }

    @DeleteMapping("/pets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int id) {
        petService.delete(id);
    }
}
