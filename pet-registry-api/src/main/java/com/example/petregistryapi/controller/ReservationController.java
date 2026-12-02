package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.ReservationRequest;
import com.example.petregistryapi.dto.ReservationResponse;
import com.example.petregistryapi.entity.ReservationStatus;
import com.example.petregistryapi.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

// The URL says whose data is touched. @PreAuthorize checks that the logged-in user may touch it.
@RestController
@RequestMapping("/api")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PreAuthorize("hasRole('ADMIN') or @access.takesPartIn(authentication, #id)")
    @GetMapping("/reservations/{id}")
    public ReservationResponse get(@PathVariable int id) {
        return reservationService.get(id);
    }

    @PreAuthorize("hasRole('ADMIN') or @access.isSelf(authentication, #ownerId)")
    @GetMapping("/owners/{ownerId}/reservations")
    public List<ReservationResponse> forOwner(@PathVariable int ownerId,
                                              @RequestParam(required = false) ReservationStatus status) {
        return reservationService.findForOwner(ownerId, status);
    }

    @PreAuthorize("hasRole('ADMIN') or @access.isSelf(authentication, #ownerId)")
    @PostMapping("/owners/{ownerId}/reservations")
    public ResponseEntity<ReservationResponse> create(@PathVariable int ownerId,
                                                      @Valid @RequestBody ReservationRequest body) {
        ReservationResponse created = reservationService.create(ownerId, body);
        return ResponseEntity.created(URI.create("/api/reservations/" + created.id())).body(created);
    }

    // PATCH = change one part of an object (here only the status)
    @PreAuthorize("hasRole('ADMIN') or @access.isSelf(authentication, #ownerId)")
    @PatchMapping("/owners/{ownerId}/reservations/{id}/cancel")
    public ReservationResponse cancel(@PathVariable int ownerId, @PathVariable int id) {
        return reservationService.cancel(ownerId, id);
    }

    // @DateTimeFormat tells Spring how to read "2027-03-15"
    @PreAuthorize("hasRole('ADMIN') or @access.isSelf(authentication, #caretakerId)")
    @GetMapping("/caretakers/{caretakerId}/reservations")
    public List<ReservationResponse> forCaretaker(
            @PathVariable int caretakerId,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reservationService.findForCaretaker(caretakerId, status, from, to);
    }

    @PreAuthorize("hasRole('ADMIN') or @access.isSelf(authentication, #caretakerId)")
    @PatchMapping("/caretakers/{caretakerId}/reservations/{id}/status")
    public ReservationResponse changeStatus(@PathVariable int caretakerId, @PathVariable int id,
                                            @RequestParam ReservationStatus to) {
        return reservationService.changeStatusByCaretaker(caretakerId, id, to);
    }
}
