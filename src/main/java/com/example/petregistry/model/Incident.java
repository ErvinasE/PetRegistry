package com.example.petregistry.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A problem that happened during the service (requirement 11). */
@Entity
@Table(name = "incidents")
public class Incident extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reported_by")
    private User reportedBy;

    private String description;
    private LocalDateTime createdAt;

    public Reservation getReservation() {
        return reservation;
    }

    public User getReportedBy() {
        return reportedBy;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toString() {
        return createdAt + " " + reportedBy + ": " + description;
    }
}
