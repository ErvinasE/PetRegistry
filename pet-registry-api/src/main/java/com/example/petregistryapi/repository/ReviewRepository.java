package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Integer> {

    List<Review> findByReservationIdOrderById(Integer reservationId);

    // One review per (reservation, author)
    boolean existsByReservationIdAndAuthorId(Integer reservationId, Integer authorId);

    boolean existsByReservationIdAndAuthorIdAndIdNot(Integer reservationId, Integer authorId, Integer id);

    // activeOnly = true hides the reviews that an administrator deactivated
    @Query("""
           SELECT r FROM Review r
           WHERE (:reservationId IS NULL OR r.reservation.id = :reservationId)
             AND (:targetUserId IS NULL OR r.targetUser.id = :targetUserId)
             AND (:targetCompanyId IS NULL OR r.targetCompany.id = :targetCompanyId)
             AND (:activeOnly = false OR r.active = true)
           ORDER BY r.id""")
    List<Review> search(@Param("reservationId") Integer reservationId, @Param("targetUserId") Integer targetUserId,
                        @Param("targetCompanyId") Integer targetCompanyId, @Param("activeOnly") boolean activeOnly);

    // The average of the ACTIVE reviews. null when there are none (the services turn that into 0).
    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.targetUser.id = :userId AND r.active = true")
    Double averageForUser(@Param("userId") Integer userId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.targetCompany.id = :companyId AND r.active = true")
    Double averageForCompany(@Param("companyId") Integer companyId);

    // The rating of a provider = its own reviews + the reviews of its caretakers. null when there are none.
    @Query("""
           SELECT AVG(r.rating) FROM Review r
           WHERE r.active = true
             AND (r.targetCompany.id = :companyId
                  OR r.targetUser.id IN (SELECT ct.id FROM Caretaker ct WHERE ct.company.id = :companyId))""")
    Double averageForProvider(@Param("companyId") Integer companyId);
}
