package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.Company;
import com.example.petregistry.repo.CompanyRepository;

import java.util.List;
import java.util.Optional;

/** Companies with Hibernate. The average rating is a @Formula in the model: the database calculates it on every read. */
public class JpaCompanyRepository extends JpaRepository<Company> implements CompanyRepository {

    public JpaCompanyRepository() {
        super(Company.class);
    }

    @Override
    public List<Company> search(String text, String city, Boolean active) {
        return JpaManager.call(s -> {
            Where where = new Where("from Company c").textIn(text, "c.name", "c.companyCode", "c.address");
            if (city != null && !city.isBlank()) {
                where.textIn(city, "c.city");
            }
            if (active != null) {
                where.and("c.active = :?", active);
            }
            return where.list(s, Company.class, "c.id");
        });
    }

    @Override
    public Optional<Company> findByCode(String companyCode) {
        if (companyCode == null) {
            return Optional.empty();
        }
        return JpaManager.call(s -> s.createQuery("from Company c where c.companyCode = :v", Company.class)
                .setParameter("v", companyCode).uniqueResultOptional());
    }
}
