package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.CareService;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.ServiceLocation;
import com.example.petregistryapi.entity.ServiceStatus;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.Species;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface CareServiceRepository extends JpaRepository<CareService, Integer> {

    // The services this caretaker is assigned to (property path: CareService.caretakers.id)
    List<CareService> findByCaretakersId(Integer caretakerId);

    // Every filter of the desktop Services tab, plus species/size/city for the app.
    // A null parameter means "don't filter". bookableOnly = true hides services that can't be booked now
    // (not ACTIVE, or the company is not active). "MEMBER OF" asks: is this value inside the species/size set?
    @Query("""
           SELECT s FROM CareService s
           WHERE (:bookableOnly = false OR (s.status = com.example.petregistryapi.entity.ServiceStatus.ACTIVE
                                            AND s.company.active = true))
             AND (:type IS NULL OR s.type = :type)
             AND (:companyId IS NULL OR s.company.id = :companyId)
             AND (:minPrice IS NULL OR s.price >= :minPrice)
             AND (:maxPrice IS NULL OR s.price <= :maxPrice)
             AND (:title IS NULL OR LOWER(s.title) LIKE LOWER(CONCAT('%', :title, '%')))
             AND (:minDuration IS NULL OR s.durationMinutes >= :minDuration)
             AND (:maxDuration IS NULL OR s.durationMinutes <= :maxDuration)
             AND (:location IS NULL OR s.location = :location)
             AND (:status IS NULL OR s.status = :status)
             AND (:species IS NULL OR :species MEMBER OF s.allowedSpecies)
             AND (:size IS NULL OR :size MEMBER OF s.allowedSizes)
             AND (:city IS NULL OR LOWER(s.company.city) = LOWER(:city))
           ORDER BY s.title""")
    List<CareService> search(@Param("bookableOnly") boolean bookableOnly,
                             @Param("type") ServiceType type, @Param("companyId") Integer companyId,
                             @Param("minPrice") BigDecimal minPrice, @Param("maxPrice") BigDecimal maxPrice,
                             @Param("title") String title,
                             @Param("minDuration") Integer minDuration, @Param("maxDuration") Integer maxDuration,
                             @Param("location") ServiceLocation location, @Param("status") ServiceStatus status,
                             @Param("species") Species species, @Param("size") PetSize size,
                             @Param("city") String city);
}
