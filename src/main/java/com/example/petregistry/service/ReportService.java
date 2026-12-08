package com.example.petregistry.service;

import com.example.petregistry.model.Incident;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.ReservationPhoto;
import com.example.petregistry.model.ServiceType;
import com.example.petregistry.repo.Repositories;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.example.petregistry.service.Checks.throwIfAny;

/**
 * The report of a service visit (requirement 11): photos and incidents.
 * The times, actions, feeding and distance are fields of the Reservation itself.
 * The caretaker writes it on the phone. On the desktop a manager reads it, and the administrator can also
 * correct the text and delete an incident (requirement 5: the administrator manages all data).
 * The real start and end stay as the status changes wrote them. Database only.
 */
public class ReportService {

    private static final int MAX_TEXT = 2000;                          // the same limits as the REST API
    private static final BigDecimal MAX_KM = new BigDecimal("200.0");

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

    /**
     * Administrator: corrects what was done, was the pet fed, and the walk distance.
     * Checked first; the reservation object is changed only when everything is valid.
     */
    public void updateReport(Reservation reservation, String actions, Boolean fed, BigDecimal walkKm) {
        CurrentUser.requireAdmin();
        String text = actions == null || actions.isBlank() ? null : actions.trim();
        Map<String, String> errors = new LinkedHashMap<>();
        if (text != null && text.length() > MAX_TEXT) {
            errors.put("actions", "Aprašymas per ilgas (daugiausia " + MAX_TEXT + " simbolių)");
        }
        if (walkKm != null) {
            if (walkKm.signum() < 0 || walkKm.compareTo(MAX_KM) > 0) {
                errors.put("walk", "Atstumas turi būti nuo 0 iki 200 km");
            } else if (reservation.getService().getType() != ServiceType.DOG_WALKING) {
                errors.put("walk", "Nueitą atstumą galima įrašyti tik vedžiojimo paslaugai");
            }
        }
        throwIfAny(errors);
        reservation.setActionsDescription(text);
        reservation.setFed(fed);
        reservation.setWalkDistanceKm(walkKm);
        Repositories.reports().saveReport(reservation);
    }

    /** Administrator: removes a wrong or inappropriate incident. */
    public void deleteIncident(Incident incident) {
        CurrentUser.requireAdmin();
        Repositories.reports().deleteIncident(incident.getId());
    }
}
