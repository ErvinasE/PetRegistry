package com.example.petregistryapi.service;

import com.example.petregistryapi.entity.CareService;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.repository.CareServiceRepository;
import org.springframework.stereotype.Component;

// Keeps the caretakers assigned to services (requirement 7) correct when a caretaker changes company:
// a caretaker can be assigned only to the services of the company he works for.
// Called by CompanyService (hire / release), CaretakerService and UserService (an administrator changes his company).
@Component
public class ServiceAssignments {

    private final CareServiceRepository serviceRepository;

    public ServiceAssignments(CareServiceRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    // Removes the caretaker from every service that is not of his current company (all of them if he has none).
    // Runs inside the caller's transaction, so the change is saved together with the new company.
    public void removeFromOtherCompanies(Caretaker caretaker) {
        Integer companyId = caretaker.getCompany() == null ? null : caretaker.getCompany().getId();
        for (CareService service : serviceRepository.findByCaretakersId(caretaker.getId())) {
            if (!service.getCompany().getId().equals(companyId)) {
                service.getCaretakers().removeIf(c -> c.getId().equals(caretaker.getId()));
            }
        }
    }
}
