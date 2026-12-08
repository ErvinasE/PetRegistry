package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "reservations")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    private PetOwner owner;

    @ManyToOne(fetch = FetchType.LAZY)
    private Pet pet;

    @ManyToOne(fetch = FetchType.LAZY)
    private CareService service;

    @ManyToOne(fetch = FetchType.LAZY)    // may be null: no caretaker chosen
    private Caretaker caretaker;

    @Column(name = "start_at")            // "start" and "end" are SQL keywords
    private LocalDateTime start;

    @Column(name = "end_at")
    private LocalDateTime end;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status;

    private BigDecimal price;
    private LocalDateTime createdAt;

    // The caretaker's report of the visit
    private LocalDateTime actualStart;
    private LocalDateTime actualEnd;
    private String actionsDescription;
    private Boolean fed;
    private BigDecimal walkDistanceKm;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public PetOwner getOwner() { return owner; }
    public Pet getPet() { return pet; }
    public CareService getService() { return service; }
    public Caretaker getCaretaker() { return caretaker; }
    public LocalDateTime getStart() { return start; }
    public LocalDateTime getEnd() { return end; }
    public ReservationStatus getStatus() { return status; }
    public BigDecimal getPrice() { return price; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getActualStart() { return actualStart; }
    public LocalDateTime getActualEnd() { return actualEnd; }
    public String getActionsDescription() { return actionsDescription; }
    public Boolean getFed() { return fed; }
    public BigDecimal getWalkDistanceKm() { return walkDistanceKm; }

    public void setOwner(PetOwner owner) { this.owner = owner; }
    public void setPet(Pet pet) { this.pet = pet; }
    public void setService(CareService service) { this.service = service; }
    public void setCaretaker(Caretaker caretaker) { this.caretaker = caretaker; }
    public void setStart(LocalDateTime start) { this.start = start; }
    public void setEnd(LocalDateTime end) { this.end = end; }
    public void setStatus(ReservationStatus status) { this.status = status; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setActualStart(LocalDateTime actualStart) { this.actualStart = actualStart; }
    public void setActualEnd(LocalDateTime actualEnd) { this.actualEnd = actualEnd; }
    public void setActionsDescription(String actionsDescription) { this.actionsDescription = actionsDescription; }
    public void setFed(Boolean fed) { this.fed = fed; }
    public void setWalkDistanceKm(BigDecimal walkDistanceKm) { this.walkDistanceKm = walkDistanceKm; }
}
