package com.example.petregistry.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A photo taken during the service. The file is on the REST server disk; the database keeps its name. */
@Entity
@Table(name = "reservation_photos")
public class ReservationPhoto extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    private String fileName;
    private String originalName;
    private String contentType;
    private Integer uploadedBy;
    private LocalDateTime uploadedAt;

    public Reservation getReservation() {
        return reservation;
    }

    public String getFileName() {
        return fileName;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getContentType() {
        return contentType;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    @Override
    public String toString() {
        return originalName != null ? originalName : fileName;
    }
}
