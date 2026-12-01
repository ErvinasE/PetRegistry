package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationRepository extends JpaRepository<Reservation, Integer> {

    // Used by the delete rules
    long countByOwnerId(Integer ownerId);

    long countByPetId(Integer petId);

    long countByCaretakerId(Integer caretakerId);
}
