package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.CaretakerResponse;
import com.example.petregistryapi.dto.ServiceResponse;
import com.example.petregistryapi.entity.CareService;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.ServiceStatus;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.Species;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CareServiceRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

// The services that companies offer. Read only.
@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final CareServiceRepository serviceRepository;

    public CatalogService(CareServiceRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    // Every service, for the HTML table
    public List<ServiceResponse> getCatalog() {
        return serviceRepository.findAll(Sort.by("id")).stream()
                .map(ServiceResponse::from)
                .toList();
    }

    // Bookable services, for the app
    public List<ServiceResponse> search(ServiceType type, Species species, PetSize size,
                                        BigDecimal maxPrice, String city) {
        return serviceRepository.search(type, species, size, maxPrice, UserRules.blankToNull(city)).stream()
                .map(ServiceResponse::from)
                .toList();
    }

    public ServiceResponse get(int id) {
        return ServiceResponse.from(findBookable(id));
    }

    public List<CaretakerResponse> caretakers(int serviceId) {
        return findBookable(serviceId).getCompany().getCaretakers().stream()
                .map(CaretakerResponse::from)
                .toList();
    }

    private CareService findBookable(int id) {
        return serviceRepository.findById(id)
                .filter(s -> s.getStatus() == ServiceStatus.ACTIVE && s.getCompany().isActive())
                .orElseThrow(() -> new NotFoundException("Paslauga nerasta: " + id));
    }
}
