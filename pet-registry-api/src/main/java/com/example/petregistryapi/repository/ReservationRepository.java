package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Reservation;
import com.example.petregistryapi.entity.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Integer> {

    // Used by the delete rules
    long countByOwnerId(Integer ownerId);

    long countByPetId(Integer petId);

    long countByCaretakerId(Integer caretakerId);

    @Query("""
           SELECT r FROM Reservation r
           WHERE r.owner.id = :ownerId
             AND (:status IS NULL OR r.status = :status)
           ORDER BY r.start""")
    List<Reservation> findForOwner(@Param("ownerId") int ownerId, @Param("status") ReservationStatus status);
}
