package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.CaretakerResponse;
import com.example.petregistryapi.dto.ServiceRequest;
import com.example.petregistryapi.dto.ServiceResponse;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.ServiceLocation;
import com.example.petregistryapi.entity.ServiceStatus;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.Species;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.CatalogService;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/services")
public class CareServiceController {

    private final CatalogService catalogService;

    public CareServiceController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    // All filters of the desktop Services tab (type ... status) plus species, size, city for the app.
    // An owner or a caretaker gets only the services that can be booked now.
    @GetMapping
    public List<ServiceResponse> list(AuthUser actor,
                                      @RequestParam(required = false) ServiceType type,
                                      @RequestParam(required = false) Integer companyId,
                                      @RequestParam(required = false) BigDecimal minPrice,
                                      @RequestParam(required = false) BigDecimal maxPrice,
                                      @RequestParam(required = false) String title,
                                      @RequestParam(required = false) Integer minDuration,
                                      @RequestParam(required = false) Integer maxDuration,
                                      @RequestParam(required = false) ServiceLocation location,
                                      @RequestParam(required = false) ServiceStatus status,
                                      @RequestParam(required = false) Species species,
                                      @RequestParam(required = false) PetSize size,
                                      @RequestParam(required = false) String city) {
        return catalogService.search(actor, type, companyId, minPrice, maxPrice, title, minDuration, maxDuration,
                location, status, species, size, city);
    }

    @GetMapping("/{id}")
    public ServiceResponse get(AuthUser actor, @PathVariable int id) {
        return catalogService.get(actor, id);
    }

    // Who can do this service: the caretakers of its company
    @GetMapping("/{id}/caretakers")
    public List<CaretakerResponse> caretakers(AuthUser actor, @PathVariable int id) {
        return catalogService.caretakers(actor, id);
    }

    @PostMapping
    public ResponseEntity<ServiceResponse> create(AuthUser actor, @Valid @RequestBody ServiceRequest body) {
        ServiceResponse created = catalogService.create(actor, body);
        return ResponseEntity.created(URI.create("/api/services/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public ServiceResponse update(AuthUser actor, @PathVariable int id, @Valid @RequestBody ServiceRequest body) {
        return catalogService.update(actor, id, body);
    }

    // 204 = deleted. 200 + the service = it has reservations, so it was only deactivated (status INACTIVE).
    @DeleteMapping("/{id}")
    public ResponseEntity<ServiceResponse> delete(AuthUser actor, @PathVariable int id) {
        return catalogService.delete(actor, id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    // "Temporarily not provided": PATCH /api/services/2/availability?temporarilyUnavailable=true (false = provided again)
    @PatchMapping("/{id}/availability")
    public ServiceResponse availability(AuthUser actor, @PathVariable int id,
                                        @RequestParam boolean temporarilyUnavailable) {
        return catalogService.setTemporarilyUnavailable(actor, id, temporarilyUnavailable);
    }
}
