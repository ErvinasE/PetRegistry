package com.example.petregistry.model;

import jakarta.persistence.*;

@Entity
@DiscriminatorValue("ADMIN")
public class Administrator extends User {
    @Override
    public Role getRole() {
        return Role.ADMIN;
    }
}
