package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// A problem that happened during the service.
@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_by")
    private User reportedBy;

    private String description;
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public Reservation getReservation() { return reservation; }
    public User getReportedBy() { return reportedBy; }
    public String getDescription() { return description; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setReservation(Reservation reservation) { this.reservation = reservation; }
    public void setReportedBy(User reportedBy) { this.reportedBy = reportedBy; }
    public void setDescription(String description) { this.description = description; }
}
