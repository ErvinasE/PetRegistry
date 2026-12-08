package com.example.petregistry.repo;

import com.example.petregistry.model.Incident;
import com.example.petregistry.model.ReservationPhoto;

import java.util.List;

/**
 * The extra parts of a service report (requirement 11): photos and incidents.
 * The times, actions, feeding and distance are columns of the reservation itself.
 * The desktop app only reads these: the caretaker fills them in on the phone.
 */
public interface ReportRepository {

    List<ReservationPhoto> photos(int reservationId);

    List<Incident> incidents(int reservationId);
}
