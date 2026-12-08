package com.example.petregistry.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A chat message on a reservation (requirement 10). readAt null = unread. editedAt null = never edited.
 * recipient null = for everybody in the reservation.
 */
@Entity
@Table(name = "messages")
public class Message extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "sender_id")
    private User sender;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "recipient_id")
    private User recipient;

    private String body;
    private LocalDateTime sentAt = LocalDateTime.now();
    private LocalDateTime readAt;
    private LocalDateTime editedAt;

    public Reservation getReservation() {
        return reservation;
    }

    public void setReservation(Reservation reservation) {
        this.reservation = reservation;
    }

    public User getSender() {
        return sender;
    }

    public void setSender(User sender) {
        this.sender = sender;
    }

    public User getRecipient() {
        return recipient;
    }

    public void setRecipient(User recipient) {
        this.recipient = recipient;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public LocalDateTime getEditedAt() {
        return editedAt;
    }

    public void setEditedAt(LocalDateTime editedAt) {
        this.editedAt = editedAt;
    }

    public boolean isEdited() {
        return editedAt != null;
    }

    /** Unread FOR this user: somebody else wrote it, it is for him (or for everybody), and it is not read yet. */
    public boolean isUnreadFor(User user) {
        return user != null && readAt == null && !user.equals(sender)
                && (recipient == null || recipient.equals(user));
    }

    @Override
    public String toString() {
        return sender + ": " + body;
    }
}
