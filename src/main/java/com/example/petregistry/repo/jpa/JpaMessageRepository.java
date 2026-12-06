package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.Message;
import com.example.petregistry.repo.MessageRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class JpaMessageRepository implements MessageRepository {

    @Override
    public List<Message> findByReservation(int reservationId) {
        return JpaManager.call(s -> s.createQuery("from Message m where m.reservation.id = :r order by m.sentAt, m.id",
                Message.class).setParameter("r", reservationId).getResultList());
    }

    @Override
    public Optional<Message> findById(int id) {
        return JpaManager.call(s -> Optional.ofNullable(s.find(Message.class, id)));
    }

    @Override
    public Message create(Message message) {
        JpaManager.run(s -> s.persist(message));
        return message;
    }

    @Override
    public void update(Message message) {
        JpaManager.run(s -> s.merge(message));
    }

    @Override
    public void delete(int id) {
        JpaManager.run(s -> s.createMutationQuery("delete from Message m where m.id = :id").setParameter("id", id).executeUpdate());
    }

    @Override
    public void markRead(int reservationId, int readerId) {
        JpaManager.run(s -> s.createMutationQuery("""
                        update Message m set m.readAt = :now
                        where m.reservation.id = :r and m.readAt is null and m.sender.id <> :u
                          and (m.recipient is null or m.recipient.id = :u)
                        """)
                .setParameter("now", LocalDateTime.now()).setParameter("r", reservationId)
                .setParameter("u", readerId).executeUpdate());
    }
}
