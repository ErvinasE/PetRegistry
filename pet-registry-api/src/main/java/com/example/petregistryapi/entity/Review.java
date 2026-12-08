package com.example.petregistryapi.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

// One row of the reviews table. The target is either a user (owner or caretaker) or a company:
// exactly one of targetUser / targetCompany is filled.
@Entity
@Table(name = "reviews")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.LAZY)
    private User author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_user_id")
    private User targetUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_company_id")
    private Company targetCompany;

    private int rating;
    private Integer petBehaviorRating;
    private String comment;
    private boolean active = true;
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public Reservation getReservation() { return reservation; }
    public User getAuthor() { return author; }
    public User getTargetUser() { return targetUser; }
    public Company getTargetCompany() { return targetCompany; }
    public int getRating() { return rating; }
    public Integer getPetBehaviorRating() { return petBehaviorRating; }
    public String getComment() { return comment; }
    public boolean isActive() { return active; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setReservation(Reservation reservation) { this.reservation = reservation; }
    public void setAuthor(User author) { this.author = author; }
    public void setTargetUser(User targetUser) { this.targetUser = targetUser; }
    public void setTargetCompany(Company targetCompany) { this.targetCompany = targetCompany; }
    public void setRating(int rating) { this.rating = rating; }
    public void setPetBehaviorRating(Integer petBehaviorRating) { this.petBehaviorRating = petBehaviorRating; }
    public void setComment(String comment) { this.comment = comment; }
    public void setActive(boolean active) { this.active = active; }
}
