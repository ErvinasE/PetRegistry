package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.ReservationRequest;
import com.example.petregistryapi.dto.ReservationResponse;
import com.example.petregistryapi.entity.ReservationStatus;
import com.example.petregistryapi.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

// Who is acting comes from the URL, because there are no login tokens.
@RestController
@RequestMapping("/api")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @GetMapping("/reservations/{id}")
    public ReservationResponse get(@PathVariable int id) {
        return reservationService.get(id);
    }

    @GetMapping("/owners/{ownerId}/reservations")
    public List<ReservationResponse> forOwner(@PathVariable int ownerId,
                                              @RequestParam(required = false) ReservationStatus status) {
        return reservationService.findForOwner(ownerId, status);
    }

    @PostMapping("/owners/{ownerId}/reservations")
    public ResponseEntity<ReservationResponse> create(@PathVariable int ownerId,
                                                      @Valid @RequestBody ReservationRequest body) {
        ReservationResponse created = reservationService.create(ownerId, body);
        return ResponseEntity.created(URI.create("/api/reservations/" + created.id())).body(created);
    }

    // PATCH = change one part of an object (here only the status)
    @PatchMapping("/owners/{ownerId}/reservations/{id}/cancel")
    public ReservationResponse cancel(@PathVariable int ownerId, @PathVariable int id) {
        return reservationService.cancel(ownerId, id);
    }

    // @DateTimeFormat tells Spring how to read "2027-03-15"
    @GetMapping("/caretakers/{caretakerId}/reservations")
    public List<ReservationResponse> forCaretaker(
            @PathVariable int caretakerId,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reservationService.findForCaretaker(caretakerId, status, from, to);
    }

    @PatchMapping("/caretakers/{caretakerId}/reservations/{id}/status")
    public ReservationResponse changeStatus(@PathVariable int caretakerId, @PathVariable int id,
                                            @RequestParam ReservationStatus to) {
        return reservationService.changeStatusByCaretaker(caretakerId, id, to);
    }
}
