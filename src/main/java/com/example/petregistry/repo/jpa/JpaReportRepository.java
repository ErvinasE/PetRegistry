package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.Incident;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.ReservationPhoto;
import com.example.petregistry.repo.ReportRepository;

import java.util.List;

public class JpaReportRepository implements ReportRepository {

    @Override
    public List<ReservationPhoto> photos(int reservationId) {
        return JpaManager.call(s -> s.createQuery("from ReservationPhoto p where p.reservation.id = :r order by p.id",
                ReservationPhoto.class).setParameter("r", reservationId).getResultList());
    }

    @Override
    public List<Incident> incidents(int reservationId) {
        return JpaManager.call(s -> s.createQuery("from Incident i where i.reservation.id = :r order by i.id",
                Incident.class).setParameter("r", reservationId).getResultList());
    }

    /** Only the three report columns: the rest of the reservation row is not touched. */
    @Override
    public void saveReport(Reservation reservation) {
        JpaManager.run(s -> s.createMutationQuery("update Reservation r set r.actionsDescription = :a, r.fed = :f, "
                        + "r.walkDistanceKm = :k where r.id = :id")
                .setParameter("a", reservation.getActionsDescription())
                .setParameter("f", reservation.getFed())
                .setParameter("k", reservation.getWalkDistanceKm())
                .setParameter("id", reservation.getId())
                .executeUpdate());
    }

    @Override
    public void deleteIncident(int id) {
        JpaManager.run(s -> s.createMutationQuery("delete from Incident i where i.id = :id")
                .setParameter("id", id).executeUpdate());
    }
}
