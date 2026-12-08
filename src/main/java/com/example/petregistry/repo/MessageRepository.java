package com.example.petregistry.repo;

import com.example.petregistry.model.Message;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Chat messages of a reservation (requirement 10). Database only. */
public interface MessageRepository {

    List<Message> findByReservation(int reservationId);

    Optional<Message> findById(int id);

    Message create(Message message);

    void update(Message message);

    void delete(int id);

    /** Sets readAt = now on every message of the reservation that the reader has not written and has not read. */
    void markRead(int reservationId, int readerId);

    /** reservation id -> how many messages are unread for this reader (the same rule as markRead). */
    Map<Integer, Long> countUnread(int readerId);
}
