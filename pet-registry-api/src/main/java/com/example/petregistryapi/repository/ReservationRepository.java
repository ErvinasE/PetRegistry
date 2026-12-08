package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Reservation;
import com.example.petregistryapi.entity.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Integer> {

    // Used by the delete rules
    long countByOwnerId(Integer ownerId);

    long countByPetId(Integer petId);

    long countByCaretakerId(Integer caretakerId);

    long countByServiceId(Integer serviceId);

    // The history of a service, newest first (Spring builds the query from the method name)
    List<Reservation> findByServiceIdOrderByStartDesc(Integer serviceId);

    // property path: reservation.service.company.id
    long countByServiceCompanyId(Integer companyId);

    // How many ACTIVE reservations of this caretaker overlap [start, end). ignoreId = a reservation being edited.
    @Query("""
           SELECT COUNT(r) FROM Reservation r
           WHERE r.caretaker.id = :caretakerId AND r.status IN :active
             AND r.start < :end AND r.end > :start
             AND (:ignoreId IS NULL OR r.id <> :ignoreId)""")
    long countOverlapping(@Param("caretakerId") Integer caretakerId,
                          @Param("active") java.util.Collection<ReservationStatus> active,
                          @Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
                          @Param("ignoreId") Integer ignoreId);

    // The reservations of a caretaker that touch [start, end) (for the day view of the calendar)
    List<Reservation> findByCaretakerIdAndStartLessThanAndEndGreaterThanOrderByStart(
            Integer caretakerId, LocalDateTime end, LocalDateTime start);

    // "Popularity" of a service = how many bookings it got (cancelled and rejected ones do not count)
    @Query("""
           SELECT COUNT(r) FROM Reservation r
           WHERE r.service.id = :serviceId
             AND r.status NOT IN (com.example.petregistryapi.entity.ReservationStatus.CANCELLED,
                                  com.example.petregistryapi.entity.ReservationStatus.REJECTED)""")
    long popularity(@Param("serviceId") Integer serviceId);

    // Every filter of the desktop Reservations tab. A null parameter means "don't filter".
    // caretakerId / companyId are the limits of a caretaker / a company manager.
    // "to" is exclusive: the service passes the start of the next day.
    // LEFT JOIN: a reservation without a caretaker must not disappear from the results.
    @Query("""
           SELECT r FROM Reservation r
           LEFT JOIN r.caretaker c
           WHERE (:status IS NULL OR r.status = :status)
             AND (:ownerId IS NULL OR r.owner.id = :ownerId)
             AND (:caretakerId IS NULL OR c.id = :caretakerId)
             AND (:companyId IS NULL OR r.service.company.id = :companyId)
             AND (:from IS NULL OR r.start >= :from)
             AND (:to IS NULL OR r.start < :to)
             AND (:text IS NULL
                  OR LOWER(r.pet.name) LIKE LOWER(CONCAT('%', :text, '%'))
                  OR LOWER(r.service.title) LIKE LOWER(CONCAT('%', :text, '%'))
                  OR LOWER(CONCAT(c.firstName, ' ', c.lastName)) LIKE LOWER(CONCAT('%', :text, '%')))
             AND (:minPrice IS NULL OR r.price >= :minPrice)
             AND (:maxPrice IS NULL OR r.price <= :maxPrice)
           ORDER BY r.id""")
    List<Reservation> search(@Param("status") ReservationStatus status, @Param("ownerId") Integer ownerId,
                             @Param("caretakerId") Integer caretakerId, @Param("companyId") Integer companyId,
                             @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                             @Param("text") String text,
                             @Param("minPrice") BigDecimal minPrice, @Param("maxPrice") BigDecimal maxPrice);
}
