package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.ReservationRequest;
import com.example.petregistryapi.dto.ReservationResponse;
import com.example.petregistryapi.entity.ReservationStatus;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    // ---- the desktop "Reservations" tab. Each role sees only its own reservations (see ReservationService).

    // @DateTimeFormat tells Spring how to read "2027-03-15"
    @GetMapping("/reservations")
    public List<ReservationResponse> search(
            AuthUser actor,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice) {
        return reservationService.search(actor, status, ownerId, from, to, search, minPrice, maxPrice);
    }

    // The reservation history of one service (requirement 7). Administrator or the manager of its company.
    @GetMapping("/services/{serviceId}/reservations")
    public List<ReservationResponse> forService(AuthUser actor, @PathVariable int serviceId) {
        return reservationService.findForService(actor, serviceId);
    }

    @GetMapping("/reservations/{id}")
    public ReservationResponse get(AuthUser actor, @PathVariable int id) {
        return reservationService.get(actor, id);
    }

    // An owner books for himself; an administrator gives "ownerId" in the body.
    @PostMapping("/reservations")
    public ResponseEntity<ReservationResponse> create(AuthUser actor, @Valid @RequestBody ReservationRequest body) {
        ReservationResponse created = reservationService.create(actor, null, body);
        return ResponseEntity.created(URI.create("/api/reservations/" + created.id())).body(created);
    }

    // Change the pet, the caretaker or the start (the owner and the service can't change)
    @PutMapping("/reservations/{id}")
    public ReservationResponse update(AuthUser actor, @PathVariable int id,
                                      @Valid @RequestBody ReservationRequest body) {
        return reservationService.update(actor, id, body);
    }

    @DeleteMapping("/reservations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(AuthUser actor, @PathVariable int id) {
        reservationService.delete(actor, id);
    }

    // PATCH = change one part of an object (here only the status). Who may choose which "to": see ReservationService.
    @PatchMapping("/reservations/{id}/status")
    public ReservationResponse changeStatus(AuthUser actor, @PathVariable int id,
                                            @RequestParam ReservationStatus to) {
        return reservationService.changeStatus(actor, id, to);
    }

    // A manager (or an administrator) chooses the caretaker. No caretakerId = no caretaker.
    @PatchMapping("/reservations/{id}/caretaker")
    public ReservationResponse assignCaretaker(AuthUser actor, @PathVariable int id,
                                               @RequestParam(required = false) Integer caretakerId) {
        return reservationService.assignCaretaker(actor, id, caretakerId);
    }

    // ---- the first URLs of the app. They still work; the owner or caretaker in the URL must be the logged-in user.

    @GetMapping("/owners/{ownerId}/reservations")
    public List<ReservationResponse> forOwner(AuthUser actor, @PathVariable int ownerId,
                                              @RequestParam(required = false) ReservationStatus status) {
        return reservationService.findForOwner(actor, ownerId, status);
    }

    @PostMapping("/owners/{ownerId}/reservations")
    public ResponseEntity<ReservationResponse> create(AuthUser actor, @PathVariable int ownerId,
                                                      @Valid @RequestBody ReservationRequest body) {
        ReservationResponse created = reservationService.create(actor, ownerId, body);
        return ResponseEntity.created(URI.create("/api/reservations/" + created.id())).body(created);
    }

    @PatchMapping("/owners/{ownerId}/reservations/{id}/cancel")
    public ReservationResponse cancel(AuthUser actor, @PathVariable int ownerId, @PathVariable int id) {
        return reservationService.cancel(actor, ownerId, id);
    }

    @GetMapping("/caretakers/{caretakerId}/reservations")
    public List<ReservationResponse> forCaretaker(
            AuthUser actor,
            @PathVariable int caretakerId,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reservationService.findForCaretaker(actor, caretakerId, status, from, to);
    }

    @PatchMapping("/caretakers/{caretakerId}/reservations/{id}/status")
    public ReservationResponse changeStatus(AuthUser actor, @PathVariable int caretakerId, @PathVariable int id,
                                            @RequestParam ReservationStatus to) {
        return reservationService.changeStatusByCaretaker(actor, caretakerId, id, to);
    }
}
