package com.example.petregistry.model;

import jakarta.persistence.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.Formula;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@DiscriminatorValue("PET_OWNER")
public class PetOwner extends User implements Rateable {
    private String address;

    // The other side of Pet.owner: no column of its own.
    @OneToMany(mappedBy = "owner", fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    private List<Pet> pets = new ArrayList<>();

    // Not a column: the database calculates it from the ACTIVE reviews every time the user is read.
    @Formula("(select coalesce(avg(r.rating), 0) from reviews r where r.target_user_id = id and r.active = true)")
    private double averageRating;

    @Override
    public Role getRole() {
        return Role.PET_OWNER;
    }

    public void addPet(Pet pet) {
        if (pet == null || pets.contains(pet)) {
            return;
        }
        // a pet has one owner: take it away from the old one first
        PetOwner oldOwner = pet.getOwner();
        if (oldOwner != null && oldOwner != this) {
            oldOwner.removePet(pet);
        }
        pets.add(pet);
        pet.setOwner(this);
    }

    public void removePet(Pet pet) {
        if (pets.remove(pet)) {
            pet.setOwner(null);
        }
    }

    public List<Pet> getPets() {
        return Collections.unmodifiableList(pets);
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    @Override
    public double getAverageRating() {
        return averageRating;
    }

    @Override
    public void setAverageRating(double averageRating) {
        this.averageRating = averageRating;
    }
}
