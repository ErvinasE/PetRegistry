package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

// Messages on a reservation (requirement 10).
public final class MessageDtos {

    private MessageDtos() {
    }

    // recipientId: one person of the reservation, or null = everybody in it
    public record MessageRequest(
            @NotBlank(message = "Žinutė negali būti tuščia")
            @Size(max = 2000, message = "Žinutė per ilga (daugiausia 2000 simbolių)") String body,
            Integer recipientId) {
    }

    public record EditMessageRequest(
            @NotBlank(message = "Žinutė negali būti tuščia")
            @Size(max = 2000, message = "Žinutė per ilga (daugiausia 2000 simbolių)") String body) {
    }

    // unread = THE CALLER has not read it yet (the app makes these rows bold). edited = editedAt is filled.
    public record MessageResponse(Integer id, Integer reservationId, Integer senderId, String senderName,
                                  Role senderRole, Integer recipientId, String recipientName, String body,
                                  LocalDateTime sentAt, LocalDateTime readAt, LocalDateTime editedAt,
                                  boolean edited, boolean mine, boolean unread) {
    }

    public record UnreadEntry(Integer reservationId, long unread) {
    }

    // Unread messages of the caller: the total and the number per reservation (for the dots in the list)
    public record UnreadSummary(long total, List<UnreadEntry> reservations) {
    }

    // The people who can write in the chat of one reservation (to choose a recipient)
    public record Participant(Integer id, String name, Role role) {
    }
}
