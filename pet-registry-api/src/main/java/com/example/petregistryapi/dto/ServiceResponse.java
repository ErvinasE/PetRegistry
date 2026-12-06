package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.CareService;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.ServiceLocation;
import com.example.petregistryapi.entity.ServiceStatus;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.Species;

import java.math.BigDecimal;
import java.util.Set;

public record ServiceResponse(Integer id, String title, String description, ServiceType type, BigDecimal price,
                              int durationMinutes, ServiceLocation location, Integer companyId,
                              String companyName, String city, Set<Species> allowedSpecies,
                              Set<PetSize> allowedSizes, ServiceStatus status) {

    public static ServiceResponse from(CareService s) {
        Company company = s.getCompany();
        // Set.copyOf reads the lazy sets now, while the database transaction is still open.
        return new ServiceResponse(s.getId(), s.getTitle(), s.getDescription(), s.getType(), s.getPrice(),
                s.getDurationMinutes(), s.getLocation(), company.getId(), company.getName(), company.getCity(),
                Set.copyOf(s.getAllowedSpecies()), Set.copyOf(s.getAllowedSizes()), s.getStatus());
    }
}
