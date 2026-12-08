package com.example.petregistry.repo;

import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.ReservationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ReservationRepository extends Repository<Reservation> {

    /**
     * Filtered list for the Reservations tab. A null argument means "don't filter by this".
     *
     * @param status  exact status
     * @param ownerId id of the pet owner who booked it
     * @param from    start date on or after this day
     * @param to      start date on or before this day
     * @param text     part of the pet name, service title or caretaker name, case-insensitive
     * @param minPrice price at least this (inclusive)
     * @param maxPrice price at most this (inclusive)
     */
    List<Reservation> search(ReservationStatus status, Integer ownerId, LocalDate from, LocalDate to,
                             String text, BigDecimal minPrice, BigDecimal maxPrice);

    // Lookups for the delete rules ("does this pet have reservations?").

    int countByPet(int petId);

    int countByOwner(int ownerId);

    int countByCaretaker(int caretakerId);

    int countByService(int serviceId);

    /** Every reservation of the service, newest first (the service's history). */
    List<Reservation> findByService(int serviceId);

    /**
     * How many ACTIVE reservations (PENDING, CONFIRMED, IN_PROGRESS) of the caretaker overlap the period start-end.
     * ignoreId: a reservation not to count (the one being edited), or null.
     */
    int countOverlapping(int caretakerId, LocalDateTime start, LocalDateTime end, Integer ignoreId);
}
