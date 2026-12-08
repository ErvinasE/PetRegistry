package com.example.petregistry.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "reviews")
public class Review extends BaseEntity {
    private int rating;
    private String comment;
    private Integer petBehaviorRating;
    private LocalDateTime createdAt = LocalDateTime.now();
    private boolean active = true;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "author_id")
    private User author;

    // The target (Rateable) is stored in two columns: a PetOwner / Caretaker, or a Company. Exactly one is filled.
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "target_user_id")
    private User targetUser;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "target_company_id")
    private Company targetCompany;

    public int getRating() {
        return rating;
    }

    public void setRating(int rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Integer getPetBehaviorRating() {
        return petBehaviorRating;
    }

    public void setPetBehaviorRating(Integer petBehaviorRating) {
        this.petBehaviorRating = petBehaviorRating;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Reservation getReservation() {
        return reservation;
    }

    /** Package-private: call reservation.addReview / removeReview so both sides stay in sync. */
    void setReservation(Reservation reservation) {
        this.reservation = reservation;
    }

    public User getAuthor() {
        return author;
    }

    public void setAuthor(User author) {
        this.author = author;
    }

    public Rateable getTarget() {
        return targetUser != null ? (Rateable) targetUser : targetCompany;
    }

    public void setTarget(Rateable target) {
        this.targetUser = target instanceof User user ? user : null;
        this.targetCompany = target instanceof Company company ? company : null;
    }

    /** A copy of the same row: the edit form changes the copy, so a failed check leaves this object as it was. */
    public Review copy() {
        Review copy = new Review();
        copy.setId(getId());
        copy.reservation = reservation;
        copy.copyStateFrom(this);
        return copy;
    }

    /** Takes the saved values from the copy (the reservation link stays). */
    public void copyStateFrom(Review other) {
        rating = other.rating;
        comment = other.comment;
        petBehaviorRating = other.petBehaviorRating;
        createdAt = other.createdAt;
        active = other.active;
        author = other.author;
        targetUser = other.targetUser;
        targetCompany = other.targetCompany;
    }

    @Override
    public String toString() {
        return author + ": " + rating + "/5";
    }
}
