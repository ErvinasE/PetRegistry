package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.*;

import java.math.BigDecimal;
import java.util.Set;

public record ServiceResponse(Integer id, String title, String description, ServiceType type, BigDecimal price,
                              int durationMinutes, ServiceLocation location, Integer companyId,
                              String companyName, String city, Set<Species> allowedSpecies,
                              Set<PetSize> allowedSizes) {

    public static ServiceResponse from(CareService s) {
        Company company = s.getCompany();
        // Set.copyOf reads the lazy sets now, while the database transaction is still open.
        return new ServiceResponse(s.getId(), s.getTitle(), s.getDescription(), s.getType(), s.getPrice(),
                s.getDurationMinutes(), s.getLocation(), company.getId(), company.getName(), company.getCity(),
                Set.copyOf(s.getAllowedSpecies()), Set.copyOf(s.getAllowedSizes()));
    }
}
