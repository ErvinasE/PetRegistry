package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Pet;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.Species;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface PetRepository extends JpaRepository<Pet, Integer> {

    // Every filter of the desktop Pets tab. A null parameter means "don't filter".
    // callerCaretakerId / callerCompanyId limit the result to pets that appear in THAT caretaker's / company's
    // reservations (a caretaker or a manager may see only those pets). Both null = no such limit.
    @Query("""
           SELECT p FROM Pet p
           WHERE (:name IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%')))
             AND (:species IS NULL OR p.species = :species)
             AND (:ownerId IS NULL OR p.owner.id = :ownerId)
             AND (:size IS NULL OR p.size = :size)
             AND (:bornFrom IS NULL OR p.birthDate >= :bornFrom)
             AND (:bornTo IS NULL OR p.birthDate <= :bornTo)
             AND (:minWeight IS NULL OR p.weightKg >= :minWeight)
             AND (:maxWeight IS NULL OR p.weightKg <= :maxWeight)
             AND (:callerCaretakerId IS NULL OR EXISTS
                   (SELECT r.id FROM Reservation r WHERE r.pet = p AND r.caretaker.id = :callerCaretakerId))
             AND (:callerCompanyId IS NULL OR EXISTS
                   (SELECT r.id FROM Reservation r WHERE r.pet = p AND r.service.company.id = :callerCompanyId))
           ORDER BY p.id""")
    List<Pet> search(@Param("name") String name, @Param("species") Species species,
                     @Param("ownerId") Integer ownerId, @Param("size") PetSize size,
                     @Param("bornFrom") LocalDate bornFrom, @Param("bornTo") LocalDate bornTo,
                     @Param("minWeight") BigDecimal minWeight, @Param("maxWeight") BigDecimal maxWeight,
                     @Param("callerCaretakerId") Integer callerCaretakerId,
                     @Param("callerCompanyId") Integer callerCompanyId);
}
