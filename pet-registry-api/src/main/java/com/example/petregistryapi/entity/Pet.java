package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "pets")
public class Pet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)    // column owner_id
    private PetOwner owner;

    private String name;

    @Enumerated(EnumType.STRING)
    private Species species;

    @Enumerated(EnumType.STRING)
    private PetSize size;

    private LocalDate birthDate;
    private BigDecimal weightKg;
    private String notes;
    private String photoPath;

    public Integer getId() { return id; }
    public PetOwner getOwner() { return owner; }
    public String getName() { return name; }
    public Species getSpecies() { return species; }
    public PetSize getSize() { return size; }
    public LocalDate getBirthDate() { return birthDate; }
    public BigDecimal getWeightKg() { return weightKg; }
    public String getNotes() { return notes; }
    public String getPhotoPath() { return photoPath; }

    public void setOwner(PetOwner owner) { this.owner = owner; }
    public void setName(String name) { this.name = name; }
    public void setSpecies(Species species) { this.species = species; }
    public void setSize(PetSize size) { this.size = size; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public void setNotes(String notes) { this.notes = notes; }
}
