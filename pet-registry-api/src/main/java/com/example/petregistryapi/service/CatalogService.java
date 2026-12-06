package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.CaretakerResponse;
import com.example.petregistryapi.dto.ServiceRequest;
import com.example.petregistryapi.dto.ServiceResponse;
import com.example.petregistryapi.entity.CareService;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.Role;
import com.example.petregistryapi.entity.ServiceLocation;
import com.example.petregistryapi.entity.ServiceStatus;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.Species;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CareServiceRepository;
import com.example.petregistryapi.repository.CompanyRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The desktop "Services" tab (the services that companies offer).
// Owners and caretakers see only the services that can be booked now. An administrator and a manager see all of them.
// Create / change / delete / pause = administrator, or the manager of the service's company.
@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final CareServiceRepository serviceRepository;
    private final CompanyRepository companyRepository;
    private final ReservationRepository reservationRepository;

    public CatalogService(CareServiceRepository serviceRepository, CompanyRepository companyRepository,
                          ReservationRepository reservationRepository) {
        this.serviceRepository = serviceRepository;
        this.companyRepository = companyRepository;
        this.reservationRepository = reservationRepository;
    }

    // Every service, for the public HTML table
    public List<ServiceResponse> getCatalog() {
        return serviceRepository.findAll(Sort.by("id")).stream()
                .map(ServiceResponse::from)
                .toList();
    }

    public List<ServiceResponse> search(AuthUser actor, ServiceType type, Integer companyId,
                                        BigDecimal minPrice, BigDecimal maxPrice, String title,
                                        Integer minDuration, Integer maxDuration, ServiceLocation location,
                                        ServiceStatus status, Species species, PetSize size, String city) {
        return serviceRepository.search(onlyBookable(actor), type, companyId, minPrice, maxPrice,
                        UserRules.blankToNull(title), minDuration, maxDuration, location, status, species, size,
                        UserRules.blankToNull(city)).stream()
                .map(ServiceResponse::from)
                .toList();
    }

    public ServiceResponse get(AuthUser actor, int id) {
        return ServiceResponse.from(findVisible(actor, id));
    }

    // Who can do this service: the caretakers of its company
    public List<CaretakerResponse> caretakers(AuthUser actor, int serviceId) {
        return findVisible(actor, serviceId).getCompany().getCaretakers().stream()
                .map(c -> CaretakerResponse.from(c, 0))
                .toList();
    }

    @Transactional
    public ServiceResponse create(AuthUser actor, ServiceRequest request) {
        actor.requireAnyOf(Role.ADMIN, Role.COMPANY_MANAGER);
        Company company;
        if (actor.isAdmin()) {
            company = request.companyId() == null ? null : companyRepository.findById(request.companyId()).orElse(null);
        } else {
            // A manager's service always goes to his own company. Another companyId is refused.
            if (request.companyId() != null && !actor.managesCompany(request.companyId())) {
                throw new ForbiddenException("Vadybininkas gali kurti paslaugas tik savo įmonei");
            }
            company = actor.companyId() == null ? null : companyRepository.findById(actor.companyId()).orElse(null);
        }
        validate(request, company);
        CareService service = new CareService();
        apply(service, request);
        service.setCompany(company);
        service.setStatus(ServiceStatus.ACTIVE);
        return ServiceResponse.from(serviceRepository.save(service));
    }

    @Transactional
    public ServiceResponse update(AuthUser actor, int id, ServiceRequest request) {
        CareService service = find(id);
        requireAdminOrManagerOfService(actor, service);
        Company company = service.getCompany();
        // Moving a service to another company is for an administrator only.
        if (request.companyId() != null && !request.companyId().equals(company.getId())) {
            actor.requireAdmin();
            company = companyRepository.findById(request.companyId()).orElse(null);
        }
        validate(request, company);
        apply(service, request);
        service.setCompany(company);
        return ServiceResponse.from(service);
    }

    // Rule: has reservations -> deactivate instead (kept for history); else delete.
    // Returns empty if really deleted, or the service (now INACTIVE) if it was only deactivated.
    @Transactional
    public Optional<ServiceResponse> delete(AuthUser actor, int id) {
        CareService service = find(id);
        requireAdminOrManagerOfService(actor, service);
        if (reservationRepository.countByServiceId(id) > 0) {
            service.setStatus(ServiceStatus.INACTIVE);
            return Optional.of(ServiceResponse.from(service));
        }
        serviceRepository.delete(service);
        return Optional.empty();
    }

    // The "temporarily not provided" button: ACTIVE <-> TEMPORARILY_UNAVAILABLE. An INACTIVE service can't be paused.
    @Transactional
    public ServiceResponse setTemporarilyUnavailable(AuthUser actor, int id, boolean flag) {
        CareService service = find(id);
        requireAdminOrManagerOfService(actor, service);
        if (service.getStatus() == ServiceStatus.INACTIVE) {
            throw new BusinessRuleException("Neaktyvios paslaugos būsenos keisti negalima");
        }
        service.setStatus(flag ? ServiceStatus.TEMPORARILY_UNAVAILABLE : ServiceStatus.ACTIVE);
        return ServiceResponse.from(service);
    }

    private static boolean onlyBookable(AuthUser actor) {
        return actor.is(Role.PET_OWNER) || actor.is(Role.CARETAKER);
    }

    private void requireAdminOrManagerOfService(AuthUser actor, CareService service) {
        if (!actor.isAdmin() && !actor.managesCompany(service.getCompany().getId())) {
            throw new ForbiddenException("Tik administratorius arba šios įmonės vadybininkas gali tai daryti");
        }
    }

    private CareService find(int id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Paslauga nerasta: " + id));
    }

    // A service the caller may see. Owners and caretakers: only bookable ones (others look like missing).
    private CareService findVisible(AuthUser actor, int id) {
        CareService service = find(id);
        if (onlyBookable(actor)
                && !(service.getStatus() == ServiceStatus.ACTIVE && service.getCompany().isActive())) {
            throw new NotFoundException("Paslauga nerasta: " + id);
        }
        return service;
    }

    // The rules of the desktop ServiceService.validate (the simple ones are on the ServiceRequest record).
    private void validate(ServiceRequest request, Company company) {
        Map<String, String> errors = new LinkedHashMap<>();
        int minutes = request.durationMinutes() == null ? 0 : request.durationMinutes();
        if (request.durationMinutes() != null && (minutes < 15 || minutes > 1440 || minutes % 15 != 0)) {
            errors.put("durationMinutes", "Trukmė turi būti 15–1440 min. ir 15 min. kartotinis");
        }
        if (company == null) {
            errors.put("companyId", "Pasirinkite įmonę");
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
    }

    private void apply(CareService service, ServiceRequest request) {
        service.setTitle(request.title());
        service.setDescription(UserRules.blankToNull(request.description()));
        service.setType(request.type());
        service.setPrice(request.price());
        service.setDurationMinutes(request.durationMinutes());
        service.setLocation(request.location());
        service.getAllowedSpecies().clear();
        service.getAllowedSpecies().addAll(new HashSet<>(request.allowedSpecies()));
        service.getAllowedSizes().clear();
        service.getAllowedSizes().addAll(new HashSet<>(request.allowedSizes()));
    }
}
