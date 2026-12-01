package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

// Spring writes the class for this interface at startup: findById, findAll, save, delete, count...
public interface ReservationRepository extends JpaRepository<Reservation, Integer> {
}
