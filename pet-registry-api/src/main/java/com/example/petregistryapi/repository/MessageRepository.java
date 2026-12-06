package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Integer> {

    List<Message> findByReservationIdOrderBySentAtAscIdAsc(Integer reservationId);

    // Unread FOR a user: somebody else wrote it, it is for him (or for everybody), and nobody has read it yet.
    @Query("""
           SELECT m FROM Message m
           WHERE m.reservation.id = :reservationId AND m.readAt IS NULL AND m.sender.id <> :userId
             AND (m.recipient IS NULL OR m.recipient.id = :userId)""")
    List<Message> findUnreadFor(@Param("reservationId") Integer reservationId, @Param("userId") Integer userId);

    // [reservationId, count] for many reservations at once
    @Query("""
           SELECT m.reservation.id, COUNT(m) FROM Message m
           WHERE m.reservation.id IN :ids AND m.readAt IS NULL AND m.sender.id <> :userId
             AND (m.recipient IS NULL OR m.recipient.id = :userId)
           GROUP BY m.reservation.id""")
    List<Object[]> countUnreadByReservation(@Param("ids") Collection<Integer> ids, @Param("userId") Integer userId);

    void deleteByReservationId(Integer reservationId);
}
