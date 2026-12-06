package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

// Spring writes the class for this interface at startup: findById, findAll, save, delete, count...
public interface CompanyRepository extends JpaRepository<Company, Integer> {

    boolean existsByCompanyCode(String companyCode);

    boolean existsByCompanyCodeAndIdNot(String companyCode, Integer id);

    @Query("""
           SELECT c FROM Company c
           WHERE (:text IS NULL
                  OR LOWER(c.name) LIKE LOWER(CONCAT('%', :text, '%'))
                  OR LOWER(c.companyCode) LIKE LOWER(CONCAT('%', :text, '%'))
                  OR LOWER(c.address) LIKE LOWER(CONCAT('%', :text, '%')))
             AND (:city IS NULL OR LOWER(c.city) LIKE LOWER(CONCAT('%', :city, '%')))
             AND (:active IS NULL OR c.active = :active)
           ORDER BY c.id""")
    List<Company> search(@Param("text") String text, @Param("city") String city,
                         @Param("active") Boolean active);
}
