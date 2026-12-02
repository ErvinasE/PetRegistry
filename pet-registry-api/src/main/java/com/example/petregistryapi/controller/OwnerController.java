package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.OwnerRequest;
import com.example.petregistryapi.dto.OwnerResponse;
import com.example.petregistryapi.service.OwnerService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/owners")
public class OwnerController {

    private final OwnerService ownerService;

    public OwnerController(OwnerService ownerService) {
        this.ownerService = ownerService;
    }

    // @RequestParam: values after "?" in the URL
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public List<OwnerResponse> list(@RequestParam(required = false) String search,
                                    @RequestParam(required = false) Boolean blocked) {
        return ownerService.search(search, blocked);
    }

    // @PathVariable: a part of the URL path
    @PreAuthorize("hasRole('ADMIN') or @access.isSelf(authentication, #id)")
    @GetMapping("/{id}")
    public OwnerResponse get(@PathVariable int id) {
        return ownerService.get(id);
    }

    // @RequestBody: the JSON sent with the request. @Valid runs the checks written on the record.
    @PostMapping
    public ResponseEntity<OwnerResponse> create(@Valid @RequestBody OwnerRequest body) {
        OwnerResponse created = ownerService.create(body);
        return ResponseEntity.created(URI.create("/api/owners/" + created.id())).body(created);   // 201
    }

    @PreAuthorize("hasRole('ADMIN') or @access.isSelf(authentication, #id)")
    @PutMapping("/{id}")
    public OwnerResponse update(@PathVariable int id, @Valid @RequestBody OwnerRequest body) {
        return ownerService.update(id, body);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)      // 204
    public void delete(@PathVariable int id) {
        ownerService.delete(id);
    }
}
