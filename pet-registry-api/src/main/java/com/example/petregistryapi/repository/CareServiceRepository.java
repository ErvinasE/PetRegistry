package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.CareService;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.Species;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface CareServiceRepository extends JpaRepository<CareService, Integer> {

    // Only bookable services. DISTINCT: the joins give one row per species and size.
    @Query("""
           SELECT DISTINCT s FROM CareService s
           JOIN s.allowedSpecies sp
           JOIN s.allowedSizes sz
           WHERE s.status = com.example.petregistryapi.entity.ServiceStatus.ACTIVE
             AND s.company.active = true
             AND (:type IS NULL OR s.type = :type)
             AND (:species IS NULL OR sp = :species)
             AND (:size IS NULL OR sz = :size)
             AND (:maxPrice IS NULL OR s.price <= :maxPrice)
             AND (:city IS NULL OR LOWER(s.company.city) = LOWER(:city))
           ORDER BY s.title""")
    List<CareService> search(@Param("type") ServiceType type, @Param("species") Species species,
                             @Param("size") PetSize size, @Param("maxPrice") BigDecimal maxPrice,
                             @Param("city") String city);
}
