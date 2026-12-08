package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.ReservationPhoto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReservationPhotoRepository extends JpaRepository<ReservationPhoto, Integer> {

    List<ReservationPhoto> findByReservationIdOrderById(Integer reservationId);
}
