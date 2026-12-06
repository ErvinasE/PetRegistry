package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// A photo taken during the service. The file is on the server disk; the database keeps its name.
@Entity
@Table(name = "reservation_photos")
public class ReservationPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Reservation reservation;

    private String fileName;
    private String originalName;
    private String contentType;
    private Integer uploadedBy;
    private LocalDateTime uploadedAt;

    @PrePersist
    void onCreate() {
        uploadedAt = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public Reservation getReservation() { return reservation; }
    public String getFileName() { return fileName; }
    public String getOriginalName() { return originalName; }
    public String getContentType() { return contentType; }
    public Integer getUploadedBy() { return uploadedBy; }
    public LocalDateTime getUploadedAt() { return uploadedAt; }

    public void setReservation(Reservation reservation) { this.reservation = reservation; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public void setUploadedBy(Integer uploadedBy) { this.uploadedBy = uploadedBy; }
}
