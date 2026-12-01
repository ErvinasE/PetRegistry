package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.CaretakerResponse;
import com.example.petregistryapi.dto.ServiceResponse;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.Species;
import com.example.petregistryapi.service.CatalogService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/services")
public class CareServiceController {

    private final CatalogService catalogService;

    public CareServiceController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<ServiceResponse> list(@RequestParam(required = false) ServiceType type,
                                      @RequestParam(required = false) Species species,
                                      @RequestParam(required = false) PetSize size,
                                      @RequestParam(required = false) BigDecimal maxPrice,
                                      @RequestParam(required = false) String city) {
        return catalogService.search(type, species, size, maxPrice, city);
    }

    @GetMapping("/{id}")
    public ServiceResponse get(@PathVariable int id) {
        return catalogService.get(id);
    }

    // Who can do this service: the caretakers of its company
    @GetMapping("/{id}/caretakers")
    public List<CaretakerResponse> caretakers(@PathVariable int id) {
        return catalogService.caretakers(id);
    }
}
