package com.example.petregistry.service;

import com.example.petregistry.model.Incident;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.ReservationPhoto;
import com.example.petregistry.repo.Repositories;

import java.util.List;

/**
 * Reads the report of a service visit (requirement 11): photos and incidents.
 * The times, actions, feeding and distance are fields of the Reservation itself.
 * The desktop app only READS it. The caretaker writes it on the phone. Database only.
 */
public class ReportService {

    public List<ReservationPhoto> photos(Reservation reservation) {
        MessageService.requireAccess(reservation);
        return Repositories.reports().photos(reservation.getId());
    }

    public List<Incident> incidents(Reservation reservation) {
        MessageService.requireAccess(reservation);
        return Repositories.reports().incidents(reservation.getId());
    }

    /** True when the caretaker wrote anything about this visit. */
    public static boolean hasReport(Reservation reservation) {
        return reservation.getActualStart() != null || reservation.getActualEnd() != null
                || reservation.getActionsDescription() != null || reservation.getFed() != null
                || reservation.getWalkDistanceKm() != null;
    }
}
