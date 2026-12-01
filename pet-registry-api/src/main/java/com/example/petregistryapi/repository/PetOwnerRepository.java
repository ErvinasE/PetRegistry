package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.PetOwner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PetOwnerRepository extends JpaRepository<PetOwner, Integer> {

    // JPQL: like SQL, but with class and field names. A null parameter means "don't filter".
    @Query("""
           SELECT o FROM PetOwner o
           WHERE (:text IS NULL
                  OR LOWER(o.firstName) LIKE LOWER(CONCAT('%', :text, '%'))
                  OR LOWER(o.lastName)  LIKE LOWER(CONCAT('%', :text, '%'))
                  OR LOWER(o.email)     LIKE LOWER(CONCAT('%', :text, '%')))
             AND (:blocked IS NULL OR o.blocked = :blocked)
           ORDER BY o.lastName, o.firstName""")
    List<PetOwner> search(@Param("text") String text, @Param("blocked") Boolean blocked);
}
