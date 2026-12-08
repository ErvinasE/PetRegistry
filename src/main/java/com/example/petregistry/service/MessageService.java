package com.example.petregistry.service;

import com.example.petregistry.model.CompanyManager;
import com.example.petregistry.model.Message;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.Role;
import com.example.petregistry.model.User;
import com.example.petregistry.repo.Repositories;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The chat of a reservation (requirement 10).
 * People of a reservation: the owner, the assigned caretaker and the managers of the service's company.
 * A manager reads and writes (only for the reservations of his own company).
 * An administrator reads and deletes, but does not write (the same rule as in the REST API).
 * Database only.
 */
public class MessageService {

    private static final int MAX_LENGTH = 1000;

    /**
     * Opens the chat: returns the messages, oldest first, and marks the ones for the user as read.
     * The messages are loaded BEFORE they are marked, so in the returned list the new ones still have
     * readAt == null: the dialog uses isUnreadFor() on them to highlight them.
     * An administrator is nobody's recipient, so his reading marks nothing (the same rule as in the REST API).
     */
    public List<Message> open(Reservation reservation) {
        requireAccess(reservation);
        User me = CurrentUser.get();
        List<Message> messages = Repositories.messages().findByReservation(reservation.getId());
        if (!CurrentUser.isAdmin()) {
            Repositories.messages().markRead(reservation.getId(), me.getId());
        }
        return messages;
    }

    /** Is the message new for the reader: somebody else wrote it, to him or to everybody, and it is not read yet. */
    public static boolean isUnreadFor(Message message, User reader) {
        if (reader == null || reader.getRole() == Role.ADMIN || message.getReadAt() != null
                || message.getSender().getId() == reader.getId()) {
            return false;
        }
        return message.getRecipient() == null || message.getRecipient().getId() == reader.getId();
    }

    /** reservation id -> number of unread messages for the logged-in user. Empty for an administrator. */
    public Map<Integer, Long> unreadCounts() {
        User me = CurrentUser.get();
        if (me == null || CurrentUser.isAdmin()) {
            return Map.of();
        }
        return Repositories.messages().countUnread(me.getId());
    }

    /** The people the user can write to (everybody in the reservation except himself). */
    public List<User> participants(Reservation reservation) {
        requireAccess(reservation);
        List<User> people = new ArrayList<>();
        people.add(reservation.getOwner());
        if (reservation.getCaretaker() != null) {
            people.add(reservation.getCaretaker());
        }
        Integer companyId = reservation.getService().getCompany() == null ? null
                : reservation.getService().getCompany().getId();
        for (User user : Repositories.users().findAll()) {
            if (user instanceof CompanyManager manager && manager.getCompany() != null
                    && companyId != null && manager.getCompany().getId() == companyId) {
                people.add(manager);
            }
        }
        people.removeIf(person -> person.equals(CurrentUser.get()));
        return people;
    }

    /** recipient null = for everybody in the reservation. */
    public Message send(Reservation reservation, User recipient, String body) {
        requireAccess(reservation);
        if (CurrentUser.isAdmin()) {
            throw new BusinessRuleException("Administratorius žinučių nerašo (gali jas skaityti ir šalinti)");
        }
        String text = checkBody(body);
        if (recipient != null && !participants(reservation).contains(recipient)) {
            throw new BusinessRuleException("Gavėjas nėra šios rezervacijos dalyvis");
        }
        Message message = new Message();
        message.setReservation(reservation);
        message.setSender(CurrentUser.get());
        message.setRecipient(recipient);
        message.setBody(text);
        return Repositories.messages().create(message);
    }

    public void edit(Message message, String body) {
        requireAccess(message.getReservation());
        if (!message.getSender().equals(CurrentUser.get())) {
            throw new BusinessRuleException("Redaguoti galima tik savo žinutę");
        }
        message.setBody(checkBody(body));
        message.setEditedAt(LocalDateTime.now());
        Repositories.messages().update(message);
    }

    /** The author deletes his own message. An administrator deletes any (moderation). */
    public void delete(Message message) {
        requireAccess(message.getReservation());
        if (!CurrentUser.isAdmin() && !message.getSender().equals(CurrentUser.get())) {
            throw new BusinessRuleException("Šalinti galima tik savo žinutę");
        }
        Repositories.messages().delete(message.getId());
    }

    private static String checkBody(String body) {
        if (body == null || body.isBlank()) {
            throw new BusinessRuleException("Žinutė negali būti tuščia");
        }
        if (body.trim().length() > MAX_LENGTH) {
            throw new BusinessRuleException("Žinutė per ilga (daugiausia " + MAX_LENGTH + " simbolių)");
        }
        return body.trim();
    }

    static void requireAccess(Reservation reservation) {
        if (CurrentUser.get() == null) {
            throw new BusinessRuleException("Pirmiausia prisijunkite");
        }
        CurrentUser.requireCompany(reservation.getService() == null ? null : reservation.getService().getCompany());
    }
}
