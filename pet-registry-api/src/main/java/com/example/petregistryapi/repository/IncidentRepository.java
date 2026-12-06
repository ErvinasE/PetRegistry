package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Incident;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidentRepository extends JpaRepository<Incident, Integer> {

    List<Incident> findByReservationIdOrderById(Integer reservationId);
}
