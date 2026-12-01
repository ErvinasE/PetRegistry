package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.ReservationRequest;
import com.example.petregistryapi.dto.ReservationResponse;
import com.example.petregistryapi.entity.*;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final PetOwnerRepository ownerRepository;
    private final PetRepository petRepository;
    private final CareServiceRepository serviceRepository;
    private final CaretakerRepository caretakerRepository;

    public ReservationService(ReservationRepository reservationRepository, PetOwnerRepository ownerRepository,
                              PetRepository petRepository, CareServiceRepository serviceRepository,
                              CaretakerRepository caretakerRepository) {
        this.reservationRepository = reservationRepository;
        this.ownerRepository = ownerRepository;
        this.petRepository = petRepository;
        this.serviceRepository = serviceRepository;
        this.caretakerRepository = caretakerRepository;
    }

    public ReservationResponse get(int id) {
        return ReservationResponse.from(find(id));
    }

    public List<ReservationResponse> findForOwner(int ownerId, ReservationStatus status) {
        findOwner(ownerId);
        return reservationRepository.findForOwner(ownerId, status).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @Transactional
    public ReservationResponse create(int ownerId, ReservationRequest request) {
        PetOwner owner = findOwner(ownerId);
        Pet pet = petRepository.findById(request.petId()).orElse(null);
        CareService service = serviceRepository.findById(request.serviceId()).orElse(null);
        Caretaker caretaker = request.caretakerId() == null
                ? null
                : caretakerRepository.findById(request.caretakerId()).orElse(null);

        Map<String, String> errors = new LinkedHashMap<>();
        if (pet == null || !pet.getOwner().getId().equals(owner.getId())) {
            errors.put("petId", "Šis gyvūnas nepriklauso šeimininkui");
        }
        if (service == null || service.getStatus() != ServiceStatus.ACTIVE) {
            errors.put("serviceId", "Ši paslauga šiuo metu neteikiama");
        } else if (pet != null && !service.accepts(pet)) {
            errors.putIfAbsent("petId", "Paslauga netinka šiam gyvūnui (rūšis ar dydis)");
        }
        if (request.caretakerId() != null && (caretaker == null || (service != null && !worksFor(caretaker, service)))) {
            errors.put("caretakerId", "Prižiūrėtojas nedirba šios paslaugos įmonėje");
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }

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

    @Transactional
    public ReservationResponse cancel(int ownerId, int id) {
        Reservation reservation = find(id);
        // Somebody else's reservation looks the same as a missing one.
        if (reservation.getOwner().getId() != ownerId) {
            throw notFound(id);
        }
        changeStatus(reservation, ReservationStatus.CANCELLED);
        return ReservationResponse.from(reservation);
    }

    public List<ReservationResponse> findForCaretaker(int caretakerId, ReservationStatus status,
                                                      LocalDate from, LocalDate to) {
        if (!caretakerRepository.existsById(caretakerId)) {
            throw new NotFoundException("Prižiūrėtojas nerastas: " + caretakerId);
        }
        // Dates -> date-times, so the whole "to" day is included
        LocalDateTime fromTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toTime = to == null ? null : to.plusDays(1).atStartOfDay();
        return reservationRepository.findForCaretaker(caretakerId, status, fromTime, toTime).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @Transactional
    public ReservationResponse changeStatusByCaretaker(int caretakerId, int id, ReservationStatus target) {
        Reservation reservation = find(id);
        if (reservation.getCaretaker() == null || reservation.getCaretaker().getId() != caretakerId) {
            throw notFound(id);
        }
        // The general table allows CANCELLED, but only the owner may cancel.
        if (target == ReservationStatus.CANCELLED) {
            throw refused(reservation.getStatus(), target);
        }
        changeStatus(reservation, target);
        return ReservationResponse.from(reservation);
    }

    private void changeStatus(Reservation reservation, ReservationStatus target) {
        if (!reservation.getStatus().canTransitionTo(target)) {
            throw refused(reservation.getStatus(), target);
        }
        reservation.setStatus(target);      // saved when the transaction ends
    }

    private BusinessRuleException refused(ReservationStatus from, ReservationStatus to) {
        return new BusinessRuleException("Būsenos keisti negalima: " + from + " → " + to);
    }

    private boolean worksFor(Caretaker caretaker, CareService service) {
        return caretaker.getCompany() != null
                && caretaker.getCompany().getId().equals(service.getCompany().getId());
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
