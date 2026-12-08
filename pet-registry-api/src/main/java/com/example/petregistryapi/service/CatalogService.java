package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.CalendarDtos.FreeSlot;
import com.example.petregistryapi.dto.CaretakerResponse;
import com.example.petregistryapi.dto.ServiceRequest;
import com.example.petregistryapi.dto.ServiceResponse;
import com.example.petregistryapi.entity.CareService;
import com.example.petregistryapi.entity.Caretaker;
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
import com.example.petregistryapi.repository.CaretakerRepository;
import com.example.petregistryapi.repository.CompanyRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.repository.ReviewRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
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
    private final ReviewRepository reviewRepository;
    private final AvailabilityService availabilityService;
    private final CaretakerService caretakerService;
    private final CaretakerRepository caretakerRepository;

    public CatalogService(CareServiceRepository serviceRepository, CompanyRepository companyRepository,
                          ReservationRepository reservationRepository, ReviewRepository reviewRepository,
                          AvailabilityService availabilityService, CaretakerService caretakerService,
                          CaretakerRepository caretakerRepository) {
        this.caretakerRepository = caretakerRepository;
        this.serviceRepository = serviceRepository;
        this.companyRepository = companyRepository;
        this.reservationRepository = reservationRepository;
        this.reviewRepository = reviewRepository;
        this.availabilityService = availabilityService;
        this.caretakerService = caretakerService;
    }

    // Every service, for the public HTML table
    public List<ServiceResponse> getCatalog() {
        return serviceRepository.findAll(Sort.by("id")).stream()
                .map(s -> toResponse(s, null, null))
                .toList();
    }

    // The database does the simple filters. Rating, free time and distance are checked here, then the list is sorted.
    public List<ServiceResponse> search(AuthUser actor, ServiceFilter f) {
        checkFilter(f);
        List<ServiceResponse> result = new ArrayList<>();
        for (CareService s : serviceRepository.search(onlyBookable(actor), f.type(), f.companyId(), f.minPrice(),
                f.maxPrice(), UserRules.blankToNull(f.title()), f.minDuration(), f.maxDuration(), f.location(),
                f.status(), f.species(), f.size(), UserRules.blankToNull(f.city()))) {
            ServiceResponse response = toResponse(s, f.lat(), f.lng());
            if (f.minRating() != null && response.companyRating() < f.minRating()) {
                continue;
            }
            if (f.maxDistanceKm() != null
                    && (response.distanceKm() == null || response.distanceKm() > f.maxDistanceKm())) {
                continue;
            }
            if (f.date() != null && !availabilityService.hasFreeSlot(s, f.date(), f.time())) {
                continue;
            }
            result.add(response);
        }
        sort(result, f);
        return result;
    }

    public ServiceResponse get(AuthUser actor, int id) {
        return toResponse(findVisible(actor, id), null, null);
    }

    // Who can do this service: the caretakers of its company that may do it (requirement 7: the assigned ones,
    // or all of them when nobody is assigned). Contact data only for those who may see it.
    public List<CaretakerResponse> caretakers(AuthUser actor, int serviceId) {
        CareService service = findVisible(actor, serviceId);
        return service.getCompany().getCaretakers().stream()
                .filter(service::canBeDoneBy)
                .map(c -> caretakerService.toResponse(actor, c))
                .toList();
    }

    // The free start times of the service on one day (the calendar, requirement 8)
    public List<FreeSlot> availability(AuthUser actor, int serviceId, LocalDate date, Integer caretakerId) {
        return availabilityService.freeSlots(findVisible(actor, serviceId), date, caretakerId);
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
        List<Caretaker> caretakers = validate(request, company);
        CareService service = new CareService();
        apply(service, request, caretakers);
        service.setCompany(company);
        service.setStatus(ServiceStatus.ACTIVE);
        return toResponse(serviceRepository.save(service), null, null);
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
        List<Caretaker> caretakers = validate(request, company);
        if (caretakers == null && company != service.getCompany()) {
            caretakers = List.of();     // moved to another company: the old company's caretakers can't stay assigned
        }
        apply(service, request, caretakers);
        service.setCompany(company);
        return toResponse(service, null, null);
    }

    // Rule: has reservations -> deactivate instead (kept for history); else delete.
    // Returns empty if really deleted, or the service (now INACTIVE) if it was only deactivated.
    @Transactional
    public Optional<ServiceResponse> delete(AuthUser actor, int id) {
        CareService service = find(id);
        requireAdminOrManagerOfService(actor, service);
        if (reservationRepository.countByServiceId(id) > 0) {
            service.setStatus(ServiceStatus.INACTIVE);
            return Optional.of(toResponse(service, null, null));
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
        return toResponse(service, null, null);
    }

    // The response with the rating, the popularity and (when the client sent its position) the distance
    private ServiceResponse toResponse(CareService s, Double lat, Double lng) {
        Double rating = reviewRepository.averageForProvider(s.getCompany().getId());
        Double distance = null;
        if (lat != null && lng != null && s.getCompany().getLatitude() != null && s.getCompany().getLongitude() != null) {
            distance = Math.round(haversineKm(lat, lng, s.getCompany().getLatitude(), s.getCompany().getLongitude()) * 10) / 10.0;
        }
        return ServiceResponse.from(s, rating == null ? 0 : Math.round(rating * 100) / 100.0,
                reservationRepository.popularity(s.getId()), distance);
    }

    // Distance over the Earth's surface between two points, in km
    static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private void checkFilter(ServiceFilter f) {
        Map<String, String> errors = new LinkedHashMap<>();
        String sort = f.sort() == null ? "title" : f.sort();
        if (!List.of("title", "price", "distance", "rating", "popularity").contains(sort)) {
            errors.put("sort", "Rikiuoti galima pagal: title, price, distance, rating, popularity");
        }
        if (f.dir() != null && !f.dir().equals("asc") && !f.dir().equals("desc")) {
            errors.put("dir", "Kryptis: asc arba desc");
        }
        boolean needsPosition = "distance".equals(sort) || f.maxDistanceKm() != null;
        if (needsPosition && (f.lat() == null || f.lng() == null)) {
            errors.put("lat", "Atstumui nurodykite lat ir lng");
        }
        if (f.minRating() != null && (f.minRating() < 0 || f.minRating() > 5)) {
            errors.put("minRating", "Įvertinimas 0–5");
        }
        if (f.time() != null && f.date() == null) {
            errors.put("date", "Laikui nurodykite ir datą");
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
    }

    // Each sort has a usual direction: price and distance go up, rating and popularity go down.
    private void sort(List<ServiceResponse> list, ServiceFilter f) {
        String sort = f.sort() == null ? "title" : f.sort();
        boolean descByDefault = sort.equals("rating") || sort.equals("popularity");
        boolean desc = f.dir() == null ? descByDefault : f.dir().equals("desc");
        Comparator<ServiceResponse> byTitle = Comparator.comparing(ServiceResponse::title, String.CASE_INSENSITIVE_ORDER);
        Comparator<ServiceResponse> comparator = switch (sort) {
            case "price" -> Comparator.comparing(ServiceResponse::price);
            case "rating" -> Comparator.comparingDouble(ServiceResponse::companyRating);
            case "popularity" -> Comparator.comparingLong(ServiceResponse::popularity);
            case "distance" -> Comparator.comparing(ServiceResponse::distanceKm, Comparator.nullsLast(Comparator.naturalOrder()));
            default -> byTitle;
        };
        if (desc) {
            comparator = comparator.reversed();
        }
        list.sort(comparator.thenComparing(byTitle));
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
    // Returns the assigned caretakers read from caretakerIds, or null when the request did not send caretakerIds.
    private List<Caretaker> validate(ServiceRequest request, Company company) {
        Map<String, String> errors = new LinkedHashMap<>();
        int minutes = request.durationMinutes() == null ? 0 : request.durationMinutes();
        if (request.durationMinutes() != null && (minutes < 15 || minutes > 1440 || minutes % 15 != 0)) {
            errors.put("durationMinutes", "Trukmė turi būti 15–1440 min. ir 15 min. kartotinis");
        }
        if (company == null) {
            errors.put("companyId", "Pasirinkite įmonę");
        }
        List<Caretaker> caretakers = null;
        if (request.caretakerIds() != null) {
            boolean hasNull = request.caretakerIds().contains(null);
            caretakers = hasNull ? List.of() : caretakerRepository.findAllById(request.caretakerIds());
            // every id must be a caretaker, and every caretaker must work for this company
            boolean allFound = !hasNull && caretakers.size() == request.caretakerIds().size();
            boolean sameCompany = company != null && caretakers.stream().allMatch(c ->
                    c.getCompany() != null && c.getCompany().getId().equals(company.getId()));
            if (!allFound || !sameCompany) {
                errors.put("caretakerIds", "Priskirti galima tik šios įmonės prižiūrėtojus");
            }
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        return caretakers;
    }

    // caretakers == null: keep the ones the service has (the request did not send caretakerIds)
    private void apply(CareService service, ServiceRequest request, List<Caretaker> caretakers) {
        if (caretakers != null) {
            service.getCaretakers().clear();
            service.getCaretakers().addAll(caretakers);
        }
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
