package com.example.petregistryapi.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;

import java.util.ArrayList;
import java.util.List;

@Entity
@DiscriminatorValue("PET_OWNER")
public class PetOwner extends User {

    private String address;

    // The other side of Pet.owner. No new column: used only for reading.
    @OneToMany(mappedBy = "owner")
    private List<Pet> pets = new ArrayList<>();

    public String getAddress() { return address; }
    public List<Pet> getPets() { return pets; }

    public void setAddress(String address) { this.address = address; }

    @Override
    public Role getRole() { return Role.PET_OWNER; }
}
