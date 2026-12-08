package com.example.petregistryapi.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;

@Entity
@DiscriminatorValue("CARETAKER")
public class Caretaker extends User {

    private String bio;
    private Integer experienceYears;

    // The most animals this caretaker looks after at the same time. null = 1.
    private Integer maxConcurrentAnimals;

    // Many caretakers work for one company. Column company_id; null = independent.
    // LAZY: the company row is loaded only when somebody asks for it.
    @ManyToOne(fetch = FetchType.LAZY)
    private Company company;

    public String getBio() { return bio; }
    public Integer getExperienceYears() { return experienceYears; }
    public Company getCompany() { return company; }
    public int getMaxAnimals() { return maxConcurrentAnimals == null ? 1 : maxConcurrentAnimals; }
    public Integer getMaxConcurrentAnimals() { return maxConcurrentAnimals; }

    public void setBio(String bio) { this.bio = bio; }
    public void setExperienceYears(Integer experienceYears) { this.experienceYears = experienceYears; }
    public void setCompany(Company company) { this.company = company; }
    public void setMaxConcurrentAnimals(Integer maxConcurrentAnimals) { this.maxConcurrentAnimals = maxConcurrentAnimals; }

    @Override
    public Role getRole() { return Role.CARETAKER; }
}
