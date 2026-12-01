package com.example.petregistryapi.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

// The API does not serve this role, but Hibernate must know every value of the `role` column.
@Entity
@DiscriminatorValue("COMPANY_MANAGER")
public class CompanyManager extends User {
}
