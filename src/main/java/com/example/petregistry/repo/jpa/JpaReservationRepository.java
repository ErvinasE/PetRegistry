package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.ReservationStatus;
import com.example.petregistry.repo.ReservationRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Reservations with Hibernate. */
public class JpaReservationRepository extends JpaRepository<Reservation> implements ReservationRepository {

    public JpaReservationRepository() {
        super(Reservation.class);
    }

    /** The date filter includes both days: from = day 00:00, to = before the next day 00:00. */
    @Override
    public List<Reservation> search(ReservationStatus status, Integer ownerId, LocalDate from, LocalDate to,
                                    String text, BigDecimal minPrice, BigDecimal maxPrice) {
        return JpaManager.call(s -> {
            Where where = new Where("from Reservation r")
                    .textIn(text, "r.pet.name", "r.service.title",
                            "concat(coalesce(r.caretaker.firstName, ''), ' ', coalesce(r.caretaker.lastName, ''))");
            if (status != null) {
                where.and("r.status = :?", status);
            }
            if (ownerId != null) {
                where.and("r.owner.id = :?", ownerId);
            }
            if (from != null) {
                where.and("r.start >= :?", from.atStartOfDay());
            }
            if (to != null) {
                where.and("r.start < :?", to.plusDays(1).atStartOfDay());
            }
            if (minPrice != null) {
                where.and("r.price >= :?", minPrice);
            }
            if (maxPrice != null) {
                where.and("r.price <= :?", maxPrice);
            }
            return where.list(s, Reservation.class, "r.id");
        });
    }

    @Override
    public int countByPet(int petId) {
        return count("r.pet.id", petId);
    }

    @Override
    public int countByOwner(int ownerId) {
        return count("r.owner.id", ownerId);
    }

    @Override
    public int countByCaretaker(int caretakerId) {
        return count("r.caretaker.id", caretakerId);
    }

    @Override
    public int countByService(int serviceId) {
        return count("r.service.id", serviceId);
    }

    @Override
    public List<Reservation> findByService(int serviceId) {
        return JpaManager.call(s -> s.createQuery(
                        "from Reservation r where r.service.id = :id order by r.start desc, r.id desc", Reservation.class)
                .setParameter("id", serviceId).getResultList());
    }

    @Override
    public int countOverlapping(int caretakerId, LocalDateTime start, LocalDateTime end, Integer ignoreId) {
        // Two periods overlap when each one starts before the other ends.
        // ignoreId -1 never matches a real id, so "null" means "ignore nothing".
        return JpaManager.call(s -> s.createQuery("""
                        select count(r) from Reservation r
                        where r.caretaker.id = :c and r.status in (:active)
                          and r.start < :end and r.end > :start and r.id <> :ignore
                        """, Long.class)
                .setParameter("c", caretakerId)
                .setParameter("active", List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED,
                        ReservationStatus.IN_PROGRESS))
                .setParameter("start", start)
                .setParameter("end", end)
                .setParameter("ignore", ignoreId == null ? -1 : ignoreId)
                .getSingleResult().intValue());
    }

    private static int count(String field, int id) {
        return JpaManager.call(s -> s.createQuery("select count(r) from Reservation r where " + field + " = :id",
                Long.class).setParameter("id", id).getSingleResult().intValue());
    }
}
