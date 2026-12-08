package com.example.petregistry.model;

import jakarta.persistence.*;

@Entity
@DiscriminatorValue("COMPANY_MANAGER")
public class CompanyManager extends User {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_id")
    private Company company;

    @Override
    public Role getRole() {
        return Role.COMPANY_MANAGER;
    }

    public Company getCompany() {
        return company;
    }

    public void setCompany(Company company) {
        this.company = company;
    }
}
