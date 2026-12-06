package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.MessageDtos.MessageRequest;
import com.example.petregistryapi.dto.MessageDtos.MessageResponse;
import com.example.petregistryapi.dto.MessageDtos.Participant;
import com.example.petregistryapi.dto.MessageDtos.UnreadEntry;
import com.example.petregistryapi.dto.MessageDtos.UnreadSummary;
import com.example.petregistryapi.dto.ReservationResponse;
import com.example.petregistryapi.entity.CompanyManager;
import com.example.petregistryapi.entity.Message;
import com.example.petregistryapi.entity.Reservation;
import com.example.petregistryapi.entity.Role;
import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.MessageRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.repository.UserRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Messages on a reservation (requirement 10).
// People of a reservation: the owner, the assigned caretaker and the managers of the service's company.
// They read and write. An administrator can read and delete, but does not write.
// Unread: "somebody else wrote it, it is for me (or for everybody), and nobody has read it yet".
// A message for everybody has one readAt: it counts as read once one person (not the sender) has read it.
@Service
@Transactional(readOnly = true)
public class MessageService {

    private final MessageRepository messageRepository;
    private final ReservationRepository reservationRepository;
    private final ReservationService reservationService;
    private final UserRepository userRepository;

    public MessageService(MessageRepository messageRepository, ReservationRepository reservationRepository,
                          ReservationService reservationService, UserRepository userRepository) {
        this.messageRepository = messageRepository;
        this.reservationRepository = reservationRepository;
        this.reservationService = reservationService;
        this.userRepository = userRepository;
    }

    public List<MessageResponse> list(AuthUser actor, int reservationId) {
        findVisible(actor, reservationId);
        return messageRepository.findByReservationIdOrderBySentAtAscIdAsc(reservationId).stream()
                .map(m -> toResponse(m, actor)).toList();
    }

    // Who can be chosen as a recipient
    public List<Participant> participants(AuthUser actor, int reservationId) {
        Reservation reservation = findVisible(actor, reservationId);
        List<Participant> result = new ArrayList<>();
        for (User user : participantsOf(reservation)) {
            result.add(new Participant(user.getId(), user.getFullName(), user.getRole()));
        }
        return result;
    }

    // Unread messages of the caller in all the reservations he sees
    public UnreadSummary unread(AuthUser actor) {
        if (actor.isAdmin()) {
            return new UnreadSummary(0, List.of());      // an administrator is nobody's recipient
        }
        List<Integer> ids = reservationService.search(actor, null, null, null, null, null, null, null).stream()
                .map(ReservationResponse::id).toList();
        if (ids.isEmpty()) {
            return new UnreadSummary(0, List.of());
        }
        List<UnreadEntry> entries = new ArrayList<>();
        long total = 0;
        for (Object[] row : messageRepository.countUnreadByReservation(ids, actor.id())) {
            long count = ((Number) row[1]).longValue();
            entries.add(new UnreadEntry(((Number) row[0]).intValue(), count));
            total += count;
        }
        return new UnreadSummary(total, entries);
    }

    @Transactional
    public MessageResponse send(AuthUser actor, int reservationId, MessageRequest request) {
        Reservation reservation = findVisible(actor, reservationId);
        if (actor.isAdmin()) {
            throw new ForbiddenException("Administratorius žinučių nerašo (gali jas skaityti ir šalinti)");
        }
        User sender = userRepository.findById(actor.id()).orElseThrow();
        User recipient = null;
        if (request.recipientId() != null) {
            recipient = participantsOf(reservation).stream()
                    .filter(u -> u.getId().equals(request.recipientId()) && !u.getId().equals(actor.id()))
                    .findFirst()
                    .orElseThrow(() -> new InvalidInputException(
                            Map.of("recipientId", "Gavėjas turi būti kitas šios rezervacijos dalyvis")));
        }
        Message message = new Message();
        message.setReservation(reservation);
        message.setSender(sender);
        message.setRecipient(recipient);
        message.setBody(request.body().trim());
        return toResponse(messageRepository.save(message), actor);
    }

    // Only the sender edits his message; "editedAt" shows that it was changed.
    @Transactional
    public MessageResponse edit(AuthUser actor, int messageId, String body) {
        Message message = findMessage(actor, messageId);
        if (message.getSender().getId() != actor.id()) {
            throw new ForbiddenException("Redaguoti galima tik savo žinutę");
        }
        message.setBody(body.trim());
        message.setEditedAt(LocalDateTime.now());
        return toResponse(message, actor);
    }

    @Transactional
    public void delete(AuthUser actor, int messageId) {
        Message message = findMessage(actor, messageId);
        if (!actor.isAdmin() && message.getSender().getId() != actor.id()) {
            throw new ForbiddenException("Šalinti galima tik savo žinutę");
        }
        messageRepository.delete(message);
    }

    // Marks everything that is unread for the caller in this reservation as read. Returns how many.
    @Transactional
    public int markRead(AuthUser actor, int reservationId) {
        findVisible(actor, reservationId);
        if (actor.isAdmin()) {
            return 0;
        }
        List<Message> unread = messageRepository.findUnreadFor(reservationId, actor.id());
        LocalDateTime now = LocalDateTime.now();
        unread.forEach(m -> m.setReadAt(now));
        return unread.size();
    }

    // ---------------------------------------------------------------- helpers

    private Reservation findVisible(AuthUser actor, int reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new NotFoundException("Rezervacija nerasta: " + reservationId));
        if (!reservationService.canSee(actor, reservation)) {
            throw new NotFoundException("Rezervacija nerasta: " + reservationId);
        }
        return reservation;
    }

    private Message findMessage(AuthUser actor, int messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new NotFoundException("Žinutė nerasta: " + messageId));
        findVisible(actor, message.getReservation().getId());
        return message;
    }

    // The owner, the assigned caretaker and the managers of the company
    private List<User> participantsOf(Reservation reservation) {
        List<User> people = new ArrayList<>();
        people.add(reservation.getOwner());
        if (reservation.getCaretaker() != null) {
            people.add(reservation.getCaretaker());
        }
        for (CompanyManager manager : userRepository.findManagersOf(reservation.getService().getCompany().getId())) {
            people.add(manager);
        }
        return people;
    }

    private MessageResponse toResponse(Message m, AuthUser actor) {
        User sender = m.getSender();
        User recipient = m.getRecipient();
        boolean forMe = recipient == null || recipient.getId() == actor.id();
        boolean unread = !actor.isAdmin() && sender.getId() != actor.id() && forMe && m.getReadAt() == null;
        return new MessageResponse(m.getId(), m.getReservation().getId(), sender.getId(), sender.getFullName(),
                sender.getRole(), recipient == null ? null : recipient.getId(),
                recipient == null ? null : recipient.getFullName(), m.getBody(), m.getSentAt(), m.getReadAt(),
                m.getEditedAt(), m.getEditedAt() != null, sender.getId() == actor.id(), unread);
    }
}
