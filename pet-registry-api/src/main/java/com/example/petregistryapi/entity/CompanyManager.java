package com.example.petregistryapi.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;

@Entity
@DiscriminatorValue("COMPANY_MANAGER")
public class CompanyManager extends User {

    // Column company_id (the same column the caretaker uses). A manager always has a company.
    @ManyToOne(fetch = FetchType.LAZY)
    private Company company;

    public Company getCompany() { return company; }

    public void setCompany(Company company) { this.company = company; }

    @Override
    public Role getRole() {
        return Role.COMPANY_MANAGER;
    }
}
