package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.Company;
import com.example.petregistry.model.Rateable;
import com.example.petregistry.model.Review;
import com.example.petregistry.model.User;
import com.example.petregistry.repo.ReviewRepository;

import java.util.List;

/** Reviews with Hibernate. The target (user OR company) is stored in two columns, see Review. */
public class JpaReviewRepository extends JpaRepository<Review> implements ReviewRepository {

    public JpaReviewRepository() {
        super(Review.class);
    }

    @Override
    public List<Review> findByReservation(int reservationId) {
        return JpaManager.call(s -> s.createQuery("from Review r where r.reservation.id = :id order by r.id",
                Review.class).setParameter("id", reservationId).getResultList());
    }

    @Override
    public List<Review> findByTarget(Rateable target) {
        String field = target instanceof Company ? "r.targetCompany.id" : "r.targetUser.id";
        int id = target instanceof Company company ? company.getId() : ((User) target).getId();
        return JpaManager.call(s -> s.createQuery("from Review r where " + field + " = :id order by r.id",
                Review.class).setParameter("id", id).getResultList());
    }
}
