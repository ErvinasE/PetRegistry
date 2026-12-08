package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.Service;
import com.example.petregistry.model.ServiceLocation;
import com.example.petregistry.model.ServiceStatus;
import com.example.petregistry.model.ServiceType;
import com.example.petregistry.repo.ServiceRepository;

import java.math.BigDecimal;
import java.util.List;

/** Services with Hibernate. Each filter that is set adds one "and ..." to the query. */
public class JpaServiceRepository extends JpaRepository<Service> implements ServiceRepository {

    public JpaServiceRepository() {
        super(Service.class);
    }

    /**
     * Not merge(): the two sets (species, sizes) of the old object belong to a closed Session, and merging them
     * made Hibernate insert rows twice. So: load the current row and copy the values onto it.
     */
    @Override
    public void update(Service service) {
        JpaManager.run(s -> {
            Service current = s.find(Service.class, service.getId());
            if (current == null) {
                throw new IllegalArgumentException("Paslauga nerasta: " + service.getId());
            }
            current.copyStateFrom(service);
        });
    }

    @Override
    public void removeCaretakerFromOtherCompanies(int caretakerId) {
        // Plain SQL: service_caretakers is a join table, it has no entity class of its own.
        // "company_id <=> x" is MySQL's null-safe "=", so a caretaker with no company loses all his services.
        JpaManager.run(s -> s.createNativeMutationQuery("""
                        DELETE sc FROM service_caretakers sc
                        JOIN services s ON s.id = sc.service_id
                        JOIN users u ON u.id = sc.caretaker_id
                        WHERE sc.caretaker_id = :c AND NOT (u.company_id <=> s.company_id)
                        """)
                .setParameter("c", caretakerId).executeUpdate());
    }

    @Override
    public List<Service> search(ServiceType type, Integer companyId, BigDecimal minPrice, BigDecimal maxPrice,
                                String title, Integer minDuration, Integer maxDuration,
                                ServiceLocation location, ServiceStatus status) {
        return JpaManager.call(s -> {
            Where where = new Where("from Service e").textIn(title, "e.title");
            if (type != null) {
                where.and("e.type = :?", type);
            }
            if (companyId != null) {
                where.and("e.company.id = :?", companyId);
            }
            if (minPrice != null) {
                where.and("e.price >= :?", minPrice);
            }
            if (maxPrice != null) {
                where.and("e.price <= :?", maxPrice);
            }
            if (minDuration != null) {
                where.and("e.durationMinutes >= :?", minDuration);
            }
            if (maxDuration != null) {
                where.and("e.durationMinutes <= :?", maxDuration);
            }
            if (location != null) {
                where.and("e.location = :?", location);
            }
            if (status != null) {
                where.and("e.status = :?", status);
            }
            return where.list(s, Service.class, "e.id");
        });
    }
}
