package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.ReservationRequest;
import com.example.petregistryapi.dto.ReservationResponse;
import com.example.petregistryapi.entity.CareService;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Pet;
import com.example.petregistryapi.entity.PetOwner;
import com.example.petregistryapi.entity.Reservation;
import com.example.petregistryapi.entity.ReservationPhoto;
import com.example.petregistryapi.entity.ReservationStatus;
import com.example.petregistryapi.entity.Role;
import com.example.petregistryapi.entity.ServiceStatus;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CareServiceRepository;
import com.example.petregistryapi.repository.CaretakerRepository;
import com.example.petregistryapi.repository.PetOwnerRepository;
import com.example.petregistryapi.repository.PetRepository;
import com.example.petregistryapi.repository.ReservationPhotoRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.repository.ReviewRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The desktop "Reservations" tab. Who sees what:
//   administrator = all, manager = reservations of his company's services,
//   caretaker = reservations assigned to him, owner = his own.
// Who changes what: see each method.
@Service
@Transactional(readOnly = true)
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final PetOwnerRepository ownerRepository;
    private final PetRepository petRepository;
    private final CareServiceRepository serviceRepository;
    private final CaretakerRepository caretakerRepository;
    private final ReviewRepository reviewRepository;
    private final AvailabilityService availabilityService;
    private final ReservationPhotoRepository photoRepository;
    private final FileStorage fileStorage;

    public ReservationService(ReservationRepository reservationRepository, PetOwnerRepository ownerRepository,
                              PetRepository petRepository, CareServiceRepository serviceRepository,
                              CaretakerRepository caretakerRepository, ReviewRepository reviewRepository,
                              AvailabilityService availabilityService, ReservationPhotoRepository photoRepository,
                              FileStorage fileStorage) {
        this.availabilityService = availabilityService;
        this.photoRepository = photoRepository;
        this.fileStorage = fileStorage;
        this.reservationRepository = reservationRepository;
        this.ownerRepository = ownerRepository;
        this.petRepository = petRepository;
        this.serviceRepository = serviceRepository;
        this.caretakerRepository = caretakerRepository;
        this.reviewRepository = reviewRepository;
    }

    // ---------------------------------------------------------------- read

    // All the filters of the desktop tab. The caller's role limits the result (see the class comment).
    public List<ReservationResponse> search(AuthUser actor, ReservationStatus status, Integer ownerId,
                                            LocalDate from, LocalDate to, String text,
                                            BigDecimal minPrice, BigDecimal maxPrice) {
        Integer ownerFilter = ownerId;
        Integer caretakerLimit = null;
        Integer companyLimit = null;
        switch (actor.role()) {
            case PET_OWNER -> {
                if (ownerId != null && ownerId != actor.id()) {
                    throw new ForbiddenException("Galite matyti tik savo rezervacijas");
                }
                ownerFilter = actor.id();
            }
            case CARETAKER -> caretakerLimit = actor.id();
            case COMPANY_MANAGER -> companyLimit = actor.companyId() == null ? -1 : actor.companyId();
            case ADMIN -> { }
        }
        return query(status, ownerFilter, caretakerLimit, companyLimit, from, to, text, minPrice, maxPrice);
    }

    public ReservationResponse get(AuthUser actor, int id) {
        Reservation reservation = find(id);
        if (!canSee(actor, reservation)) {
            throw notFound(id);
        }
        return ReservationResponse.from(reservation);
    }

    // The old URL /owners/{ownerId}/reservations
    public List<ReservationResponse> findForOwner(AuthUser actor, int ownerId, ReservationStatus status) {
        actor.requireAdminOrSelf(ownerId);
        findOwner(ownerId);
        return query(status, ownerId, null, null, null, null, null, null, null);
    }

    // The old URL /caretakers/{caretakerId}/reservations
    public List<ReservationResponse> findForCaretaker(AuthUser actor, int caretakerId, ReservationStatus status,
                                                      LocalDate from, LocalDate to) {
        actor.requireAdminOrSelf(caretakerId);
        if (!caretakerRepository.existsById(caretakerId)) {
            throw new NotFoundException("Prižiūrėtojas nerastas: " + caretakerId);
        }
        return query(status, null, caretakerId, null, from, to, null, null, null);
    }

    // The reservation history of one service (requirement 7): every status, newest first.
    // Only an administrator or the manager of the service's company may see it.
    public List<ReservationResponse> findForService(AuthUser actor, int serviceId) {
        CareService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new NotFoundException("Paslauga nerasta: " + serviceId));
        if (!actor.isAdmin() && !actor.managesCompany(service.getCompany().getId())) {
            throw new ForbiddenException("Paslaugos istoriją mato tik administratorius arba šios įmonės vadybininkas");
        }
        return reservationRepository.findByServiceIdOrderByStartDesc(serviceId).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    // ---------------------------------------------------------------- create / change / delete

    // An owner books for himself. An administrator books for any owner (ownerId in the URL or in the body).
    @Transactional
    public ReservationResponse create(AuthUser actor, Integer pathOwnerId, ReservationRequest request) {
        actor.requireAnyOf(Role.ADMIN, Role.PET_OWNER);
        Integer ownerId = pathOwnerId != null ? pathOwnerId : request.ownerId();
        if (actor.is(Role.PET_OWNER)) {
            if (ownerId != null && ownerId != actor.id()) {
                throw new ForbiddenException("Galite rezervuoti tik sau");
            }
            ownerId = actor.id();
        } else if (ownerId == null) {
            throw new InvalidInputException(Map.of("ownerId", "Pasirinkite šeimininką"));
        }
        PetOwner owner = findOwner(ownerId);
        // Requirement 3: a blocked user can't create new reservations, also not through an administrator
        if (owner.isBlocked()) {
            throw new InvalidInputException(Map.of("ownerId", "Šeimininkas užblokuotas: naujų rezervacijų kurti negalima"));
        }
        Pet pet = petRepository.findById(request.petId()).orElse(null);
        CareService service = serviceRepository.findById(request.serviceId()).orElse(null);
        Caretaker caretaker = findCaretakerOrNull(request.caretakerId());

        checkRequest(owner, pet, service, caretaker, request.caretakerId(), request.start(), null);

        Reservation reservation = new Reservation();
        reservation.setOwner(owner);
        reservation.setPet(pet);
        reservation.setService(service);
        reservation.setCaretaker(caretaker);
        reservation.setStart(request.start());
        // Calculated here. If the client could send them, it could choose its own price.
        reservation.setEnd(request.start().plusMinutes(service.getDurationMinutes()));
        reservation.setPrice(service.getPrice());
        reservation.setStatus(ReservationStatus.PENDING);
        return ReservationResponse.from(reservationRepository.save(reservation));
    }

    // The desktop edit form: the owner and the service are fixed; the pet, the caretaker and the start can change.
    // Only while the visit has not started: an administrator PENDING or CONFIRMED, an owner (his own) PENDING.
    @Transactional
    public ReservationResponse update(AuthUser actor, int id, ReservationRequest request) {
        actor.requireAnyOf(Role.ADMIN, Role.PET_OWNER);
        Reservation reservation = find(id);
        if (!canSee(actor, reservation)) {
            throw notFound(id);
        }
        ReservationStatus status = reservation.getStatus();
        boolean editable = status == ReservationStatus.PENDING
                || (actor.isAdmin() && status == ReservationStatus.CONFIRMED);
        if (!editable) {
            throw new BusinessRuleException("Rezervacija jau „" + status + "“, jos duomenų keisti negalima");
        }
        Map<String, String> fixed = new LinkedHashMap<>();
        if (!reservation.getService().getId().equals(request.serviceId())) {
            fixed.put("serviceId", "Paslaugos keisti negalima. Atšaukite ir sukurkite naują rezervaciją");
        }
        if (request.ownerId() != null && !reservation.getOwner().getId().equals(request.ownerId())) {
            fixed.put("ownerId", "Šeimininko keisti negalima. Atšaukite ir sukurkite naują rezervaciją");
        }
        if (!fixed.isEmpty()) {
            throw new InvalidInputException(fixed);
        }
        Pet pet = petRepository.findById(request.petId()).orElse(null);
        Caretaker caretaker = findCaretakerOrNull(request.caretakerId());
        checkRequest(reservation.getOwner(), pet, reservation.getService(), caretaker, request.caretakerId(),
                request.start(), id);

        reservation.setPet(pet);
        reservation.setCaretaker(caretaker);
        reservation.setStart(request.start());
        // The end follows the start. The price stays as it was when booked.
        reservation.setEnd(request.start().plusMinutes(reservation.getService().getDurationMinutes()));
        return ReservationResponse.from(reservation);
    }

    // Rule: delete its reviews, then the reservation. Administrator only. One transaction.
    @Transactional
    public void delete(AuthUser actor, int id) {
        actor.requireAdmin();
        Reservation reservation = find(id);
        reviewRepository.deleteAll(reviewRepository.findByReservationIdOrderById(id));
        // The messages, photo rows and incidents go with it (ON DELETE CASCADE); the photo files are removed here.
        // (the photo rows are removed here too: they are loaded in memory and must not point at a deleted reservation)
        List<ReservationPhoto> photos = photoRepository.findByReservationIdOrderById(id);
        photos.forEach(p -> fileStorage.delete(p.getFileName()));
        photoRepository.deleteAll(photos);
        reservationRepository.delete(reservation);
    }

    // The desktop "change status" button. The general table is in ReservationStatus.canTransitionTo.
    // On top of it, WHO may do which change:
    //   administrator: any step of the table      owner (his own): only CANCELLED
    //   caretaker (assigned) and manager (his company): everything except CANCELLED
    @Transactional
    public ReservationResponse changeStatus(AuthUser actor, int id, ReservationStatus target) {
        Reservation reservation = find(id);
        if (!canSee(actor, reservation)) {
            throw notFound(id);
        }
        boolean roleAllows = switch (actor.role()) {
            case ADMIN -> true;
            case PET_OWNER -> target == ReservationStatus.CANCELLED;
            case CARETAKER, COMPANY_MANAGER -> target != ReservationStatus.CANCELLED;
        };
        if (!roleAllows || !reservation.getStatus().canTransitionTo(target)) {
            throw refused(reservation.getStatus(), target);
        }
        reservation.setStatus(target);      // saved when the transaction ends
        // The real start and end of the visit (requirement 11) are noted when the caretaker starts / finishes it.
        if (target == ReservationStatus.IN_PROGRESS && reservation.getActualStart() == null) {
            reservation.setActualStart(LocalDateTime.now());
        }
        if (target == ReservationStatus.COMPLETED) {
            if (reservation.getActualStart() == null) {
                reservation.setActualStart(LocalDateTime.now());
            }
            reservation.setActualEnd(LocalDateTime.now());
        }
        return ReservationResponse.from(reservation);
    }

    // The old URL /owners/{ownerId}/reservations/{id}/cancel
    @Transactional
    public ReservationResponse cancel(AuthUser actor, int ownerId, int id) {
        actor.requireAnyOf(Role.ADMIN, Role.PET_OWNER);
        actor.requireAdminOrSelf(ownerId);      // the owner in the URL must be the caller (like the other old URLs)
        Reservation reservation = find(id);
        // Somebody else's reservation looks the same as a missing one.
        if (reservation.getOwner().getId() != ownerId) {
            throw notFound(id);
        }
        return changeStatus(actor, id, ReservationStatus.CANCELLED);
    }

    // The old URL /caretakers/{caretakerId}/reservations/{id}/status
    @Transactional
    public ReservationResponse changeStatusByCaretaker(AuthUser actor, int caretakerId, int id,
                                                       ReservationStatus target) {
        actor.requireAnyOf(Role.ADMIN, Role.CARETAKER);
        actor.requireAdminOrSelf(caretakerId);
        Reservation reservation = find(id);
        if (reservation.getCaretaker() == null || reservation.getCaretaker().getId() != caretakerId) {
            throw notFound(id);
        }
        return changeStatus(actor, id, target);
    }

    // Choose (or clear, with caretakerId = null) the caretaker. The manager of the service's company does this.
    @Transactional
    public ReservationResponse assignCaretaker(AuthUser actor, int id, Integer caretakerId) {
        actor.requireAnyOf(Role.ADMIN, Role.COMPANY_MANAGER);
        Reservation reservation = find(id);
        if (!canSee(actor, reservation)) {
            throw notFound(id);
        }
        ReservationStatus status = reservation.getStatus();
        if (status != ReservationStatus.PENDING && status != ReservationStatus.CONFIRMED) {
            throw new BusinessRuleException("Rezervacija jau „" + status + "“, jos duomenų keisti negalima");
        }
        Caretaker caretaker = findCaretakerOrNull(caretakerId);
        if (caretakerId != null && (caretaker == null || !worksFor(caretaker, reservation.getService()))) {
            throw new InvalidInputException(Map.of("caretakerId", "Prižiūrėtojas nedirba šios paslaugos įmonėje"));
        }
        if (caretaker != null && !reservation.getService().canBeDoneBy(caretaker)) {
            throw new InvalidInputException(Map.of("caretakerId", "Prižiūrėtojas nepriskirtas šiai paslaugai"));
        }
        if (caretaker != null && !availabilityService.isFree(reservation.getService(), caretaker,
                reservation.getStart(), reservation.getId())) {
            throw new InvalidInputException(Map.of("caretakerId",
                    "Prižiūrėtojas šiuo metu užimtas arba nedirba (darbo laikas, pertrauka, atostogos ar daug gyvūnų)"));
        }
        reservation.setCaretaker(caretaker);
        return ReservationResponse.from(reservation);
    }

    // ---------------------------------------------------------------- helpers

    private List<ReservationResponse> query(ReservationStatus status, Integer ownerId, Integer caretakerId,
                                            Integer companyId, LocalDate from, LocalDate to, String text,
                                            BigDecimal minPrice, BigDecimal maxPrice) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidInputException(Map.of("from", "Data „Nuo“ negali būti vėlesnė už datą „Iki“"));
        }
        // Dates -> date-times, so the whole "to" day is included
        LocalDateTime fromTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toTime = to == null ? null : to.plusDays(1).atStartOfDay();
        return reservationRepository.search(status, ownerId, caretakerId, companyId, fromTime, toTime,
                        UserRules.blankToNull(text), minPrice, maxPrice).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    // The rules of the desktop ReservationService.validate, for a visit that has not started yet.
    // Also the calendar (requirement 8): the start must be free for the chosen caretaker, or for anybody of the company.
    private void checkRequest(PetOwner owner, Pet pet, CareService service, Caretaker caretaker, Integer caretakerId,
                              LocalDateTime start, Integer ignoreReservationId) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (pet == null || !pet.getOwner().getId().equals(owner.getId())) {
            errors.put("petId", "Šis gyvūnas nepriklauso šeimininkui");
        }
        if (service == null || service.getStatus() != ServiceStatus.ACTIVE || !service.getCompany().isActive()) {
            errors.put("serviceId", "Ši paslauga šiuo metu neteikiama");
        } else if (pet != null && !service.accepts(pet)) {
            errors.putIfAbsent("petId", "Paslauga netinka šiam gyvūnui (rūšis ar dydis)");
        }
        if (caretakerId != null && (caretaker == null || (service != null && !worksFor(caretaker, service)))) {
            errors.put("caretakerId", "Prižiūrėtojas nedirba šios paslaugos įmonėje");
        } else if (caretaker != null && service != null && !service.canBeDoneBy(caretaker)) {
            errors.put("caretakerId", "Prižiūrėtojas nepriskirtas šiai paslaugai");     // requirement 7
        }
        if (errors.isEmpty() && service != null) {
            boolean free = caretaker != null
                    ? availabilityService.isFree(service, caretaker, start, ignoreReservationId)
                    : availabilityService.anyoneFree(service, start, ignoreReservationId);
            if (!free) {
                errors.put("start", "Šiuo laiku paslauga neprieinama (ne darbo laikas, pertrauka, atostogos arba visi užimti)");
            }
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
    }

    // Can this user see this reservation at all?
    boolean canSee(AuthUser actor, Reservation r) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case PET_OWNER -> r.getOwner().getId() == actor.id();
            case CARETAKER -> r.getCaretaker() != null && r.getCaretaker().getId() == actor.id();
            case COMPANY_MANAGER -> actor.managesCompany(r.getService().getCompany().getId());
        };
    }

    private BusinessRuleException refused(ReservationStatus from, ReservationStatus to) {
        return new BusinessRuleException("Būsenos keisti negalima: " + from + " → " + to);
    }

    private boolean worksFor(Caretaker caretaker, CareService service) {
        return caretaker.getCompany() != null
                && caretaker.getCompany().getId().equals(service.getCompany().getId());
    }

    private Caretaker findCaretakerOrNull(Integer caretakerId) {
        return caretakerId == null ? null : caretakerRepository.findById(caretakerId).orElse(null);
    }

    private Reservation find(int id) {
        return reservationRepository.findById(id).orElseThrow(() -> notFound(id));
    }

    private NotFoundException notFound(int id) {
        return new NotFoundException("Rezervacija nerasta: " + id);
    }

    private PetOwner findOwner(int ownerId) {
        return ownerRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Šeimininkas nerastas: " + ownerId));
    }
}
