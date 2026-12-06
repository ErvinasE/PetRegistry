package com.example.petregistry.model;

import jakarta.persistence.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.Formula;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "reservations")
public class Reservation extends BaseEntity {
    @Column(name = "start_at")          // "start" and "end" are SQL keywords
    private LocalDateTime start;

    @Column(name = "end_at")
    private LocalDateTime end;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status = ReservationStatus.PENDING;
    private BigDecimal price;
    private LocalDateTime createdAt = LocalDateTime.now();

    // The caretaker's report of the visit (requirement 11)
    private LocalDateTime actualStart;
    private LocalDateTime actualEnd;
    private String actionsDescription;
    private Boolean fed;
    private BigDecimal walkDistanceKm;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "owner_id")
    private PetOwner owner;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "pet_id")
    private Pet pet;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "service_id")
    private Service service;

    @ManyToOne(fetch = FetchType.EAGER)      // may be null: no caretaker chosen
    @JoinColumn(name = "caretaker_id")
    private Caretaker caretaker;

    // The other side of Review.reservation: no column of its own.
    @OneToMany(mappedBy = "reservation", fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    private List<Review> reviews = new ArrayList<>();

    public void confirm() {
        moveTo(ReservationStatus.CONFIRMED);
    }

    public void reject() {
        moveTo(ReservationStatus.REJECTED);
    }

    public void cancel() {
        moveTo(ReservationStatus.CANCELLED);
    }

    public void start() {
        moveTo(ReservationStatus.IN_PROGRESS);
    }

    public void complete() {
        moveTo(ReservationStatus.COMPLETED);
    }

    private void moveTo(ReservationStatus target) {
        if (!status.canMoveTo(target)) {
            throw new IllegalStateException(
                    "Negalima keisti būsenos iš „" + status + "“ į „" + target + "“");
        }
        status = target;
    }

    public boolean isParticipant(User u) {
        return u != null && (u.equals(owner) || u.equals(caretaker));
    }

    public void addReview(Review r) {
        if (r == null || reviews.contains(r)) {
            return;
        }
        reviews.add(r);
        r.setReservation(this);
    }

    public void removeReview(Review r) {
        if (reviews.remove(r)) {
            r.setReservation(null);
        }
    }

    public List<Review> getReviews() {
        return Collections.unmodifiableList(reviews);
    }

    public LocalDateTime getStart() {
        return start;
    }

    public void setStart(LocalDateTime start) {
        this.start = start;
    }

    public LocalDateTime getEnd() {
        return end;
    }

    public void setEnd(LocalDateTime end) {
        this.end = end;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    /** For loading from storage only. Use confirm() / cancel() / ... to change status in the app. */
    public void setStatus(ReservationStatus status) {
        this.status = status;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public LocalDateTime getActualStart() {
        return actualStart;
    }

    public void setActualStart(LocalDateTime actualStart) {
        this.actualStart = actualStart;
    }

    public LocalDateTime getActualEnd() {
        return actualEnd;
    }

    public void setActualEnd(LocalDateTime actualEnd) {
        this.actualEnd = actualEnd;
    }

    public String getActionsDescription() {
        return actionsDescription;
    }

    public void setActionsDescription(String actionsDescription) {
        this.actionsDescription = actionsDescription;
    }

    public Boolean getFed() {
        return fed;
    }

    public void setFed(Boolean fed) {
        this.fed = fed;
    }

    public BigDecimal getWalkDistanceKm() {
        return walkDistanceKm;
    }

    public void setWalkDistanceKm(BigDecimal walkDistanceKm) {
        this.walkDistanceKm = walkDistanceKm;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public PetOwner getOwner() {
        return owner;
    }

    public void setOwner(PetOwner owner) {
        this.owner = owner;
    }

    public Pet getPet() {
        return pet;
    }

    public void setPet(Pet pet) {
        this.pet = pet;
    }

    public Service getService() {
        return service;
    }

    public void setService(Service service) {
        this.service = service;
    }

    public Caretaker getCaretaker() {
        return caretaker;
    }

    public void setCaretaker(Caretaker caretaker) {
        this.caretaker = caretaker;
    }

    @Override
    public String toString() {
        return service + " – " + pet + ", " + start;
    }
}
