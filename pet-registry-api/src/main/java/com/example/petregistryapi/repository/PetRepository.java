package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Pet;
import com.example.petregistryapi.entity.Species;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PetRepository extends JpaRepository<Pet, Integer> {

    @Query("""
           SELECT p FROM Pet p
           WHERE p.owner.id = :ownerId
             AND (:species IS NULL OR p.species = :species)
           ORDER BY p.name""")
    List<Pet> search(@Param("ownerId") int ownerId, @Param("species") Species species);
}
