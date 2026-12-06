package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.Pet;
import com.example.petregistry.model.PetSize;
import com.example.petregistry.model.Species;
import com.example.petregistry.repo.PetRepository;

import java.time.LocalDate;
import java.util.List;

/** Pets with Hibernate. */
public class JpaPetRepository extends JpaRepository<Pet> implements PetRepository {

    public JpaPetRepository() {
        super(Pet.class);
    }

    @Override
    public List<Pet> search(String name, Species species, Integer ownerId, PetSize size,
                            LocalDate bornFrom, LocalDate bornTo, Double minWeight, Double maxWeight) {
        return JpaManager.call(s -> {
            Where where = new Where("from Pet e").textIn(name, "e.name");
            if (species != null) {
                where.and("e.species = :?", species);
            }
            if (ownerId != null) {
                where.and("e.owner.id = :?", ownerId);
            }
            if (size != null) {
                where.and("e.size = :?", size);
            }
            if (bornFrom != null) {
                where.and("e.birthDate >= :?", bornFrom);
            }
            if (bornTo != null) {
                where.and("e.birthDate <= :?", bornTo);
            }
            if (minWeight != null) {
                where.and("e.weightKg >= :?", minWeight);
            }
            if (maxWeight != null) {
                where.and("e.weightKg <= :?", maxWeight);
            }
            return where.list(s, Pet.class, "e.id");
        });
    }
}
