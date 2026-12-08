package com.example.petregistry.model;

import jakarta.persistence.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.Formula;

@Entity
@DiscriminatorValue("CARETAKER")
public class Caretaker extends User implements Rateable {
    private String bio;
    private int experienceYears;

    // The most animals at the same time (requirement 8). null = 1.
    private Integer maxConcurrentAnimals;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_id")
    private Company company;

    @Formula("(select coalesce(avg(r.rating), 0) from reviews r where r.target_user_id = id and r.active = true)")
    private double averageRating;

    @Override
    public Role getRole() {
        return Role.CARETAKER;
    }

    /** How many animals at the same time (a missing value means 1). */
    public int getMaxAnimals() {
        return maxConcurrentAnimals == null ? 1 : maxConcurrentAnimals;
    }

    public Integer getMaxConcurrentAnimals() {
        return maxConcurrentAnimals;
    }

    public void setMaxConcurrentAnimals(Integer maxConcurrentAnimals) {
        this.maxConcurrentAnimals = maxConcurrentAnimals;
    }

    public boolean isIndependent() {
        return company == null;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public int getExperienceYears() {
        return experienceYears;
    }

    public void setExperienceYears(int experienceYears) {
        this.experienceYears = experienceYears;
    }

    public Company getCompany() {
        return company;
    }

    /** Package-private: call company.hireCaretaker / releaseCaretaker so both sides stay in sync. */
    void setCompany(Company company) {
        this.company = company;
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
