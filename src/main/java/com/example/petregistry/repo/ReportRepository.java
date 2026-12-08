package com.example.petregistry.repo;

import com.example.petregistry.model.Incident;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.ReservationPhoto;

import java.util.List;

/**
 * The extra parts of a service report (requirement 11): photos and incidents.
 * The times, actions, feeding and distance are columns of the reservation itself.
 * The caretaker fills them in on the phone. On the desktop the administrator can correct the report text
 * and delete an incident (requirement 5). Photos are deleted only through the REST API (it removes the files too).
 */
public interface ReportRepository {

    List<ReservationPhoto> photos(int reservationId);

    List<Incident> incidents(int reservationId);

    /** Saves actionsDescription, fed and walkDistanceKm of the reservation. */
    void saveReport(Reservation reservation);

    void deleteIncident(int id);
}
