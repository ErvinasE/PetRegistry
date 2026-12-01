package com.example.petregistryapi.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("PET_OWNER")
public class PetOwner extends User {

    private String address;

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
}
