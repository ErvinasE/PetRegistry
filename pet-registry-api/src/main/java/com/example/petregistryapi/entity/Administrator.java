package com.example.petregistryapi.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("ADMIN")
public class Administrator extends User {

    @Override
    public Role getRole() {
        return Role.ADMIN;
    }
}
