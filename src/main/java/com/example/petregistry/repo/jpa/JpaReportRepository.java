package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.Incident;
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
}
