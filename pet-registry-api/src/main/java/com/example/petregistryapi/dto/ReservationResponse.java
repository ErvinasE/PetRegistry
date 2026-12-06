package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Reservation;
import com.example.petregistryapi.entity.ReservationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ReservationResponse(Integer id, ReservationStatus status, LocalDateTime start, LocalDateTime end,
                                  BigDecimal price, Integer ownerId, String ownerName, Integer petId,
                                  String petName, Integer serviceId, String serviceTitle, Integer companyId,
                                  Integer caretakerId, String caretakerName, LocalDateTime createdAt) {

    public static ReservationResponse from(Reservation r) {
        Caretaker caretaker = r.getCaretaker();     // may be null
        return new ReservationResponse(r.getId(), r.getStatus(), r.getStart(), r.getEnd(), r.getPrice(),
                r.getOwner().getId(), r.getOwner().getFullName(),
                r.getPet().getId(), r.getPet().getName(),
                r.getService().getId(), r.getService().getTitle(), r.getService().getCompany().getId(),
                caretaker == null ? null : caretaker.getId(),
                caretaker == null ? null : caretaker.getFullName(),
                r.getCreatedAt());
    }
}
