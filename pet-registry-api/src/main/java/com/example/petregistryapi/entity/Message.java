package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// A chat message on a reservation. readAt null = unread. editedAt null = never edited.
@Entity
@Table(name = "messages")
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.LAZY)
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY)      // null = for everybody in the reservation
    private User recipient;

    private String body;
    private LocalDateTime sentAt;
    private LocalDateTime readAt;
    private LocalDateTime editedAt;

    @PrePersist
    void onCreate() {
        sentAt = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public Reservation getReservation() { return reservation; }
    public User getSender() { return sender; }
    public User getRecipient() { return recipient; }
    public String getBody() { return body; }
    public LocalDateTime getSentAt() { return sentAt; }
    public LocalDateTime getReadAt() { return readAt; }
    public LocalDateTime getEditedAt() { return editedAt; }

    public void setReservation(Reservation reservation) { this.reservation = reservation; }
    public void setSender(User sender) { this.sender = sender; }
    public void setRecipient(User recipient) { this.recipient = recipient; }
    public void setBody(String body) { this.body = body; }
    public void setReadAt(LocalDateTime readAt) { this.readAt = readAt; }
    public void setEditedAt(LocalDateTime editedAt) { this.editedAt = editedAt; }
}
