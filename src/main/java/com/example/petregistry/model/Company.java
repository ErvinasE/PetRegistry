package com.example.petregistry.model;

import jakarta.persistence.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.Formula;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "companies")
public class Company extends BaseEntity implements Rateable {
    private String name;
    private String companyCode;
    private String city;
    private String address;
    private boolean active = true;
    private Double latitude;        // optional, for the distance search
    private Double longitude;

    // The other sides of Service.company and Caretaker.company: no columns of their own.
    @OneToMany(mappedBy = "company", fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    private List<Service> services = new ArrayList<>();

    @OneToMany(mappedBy = "company", fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    private List<Caretaker> caretakers = new ArrayList<>();

    // Not a column: the average of the ACTIVE reviews of the company, calculated by the database.
    @Formula("(select coalesce(avg(r.rating), 0) from reviews r where r.target_company_id = id and r.active = true)")
    private double averageRating;

    public void addService(Service s) {
        if (s == null || services.contains(s)) {
            return;
        }
        Company oldCompany = s.getCompany();
        if (oldCompany != null && oldCompany != this) {
            oldCompany.removeService(s);
        }
        services.add(s);
        s.setCompany(this);
    }

    public void removeService(Service s) {
        if (services.remove(s)) {
            s.setCompany(null);
        }
    }

    public void hireCaretaker(Caretaker c) {
        if (c == null || caretakers.contains(c)) {
            return;
        }
        Company oldCompany = c.getCompany();
        if (oldCompany != null && oldCompany != this) {
            oldCompany.releaseCaretaker(c);
        }
        caretakers.add(c);
        c.setCompany(this);
    }

    public void releaseCaretaker(Caretaker c) {
        if (caretakers.remove(c)) {
            c.setCompany(null);
        }
    }

    public List<Service> getServices() {
        return Collections.unmodifiableList(services);
    }

    public List<Caretaker> getCaretakers() {
        return Collections.unmodifiableList(caretakers);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCompanyCode() {
        return companyCode;
    }

    public void setCompanyCode(String companyCode) {
        this.companyCode = companyCode;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public double getAverageRating() {
        return averageRating;
    }

    @Override
    public void setAverageRating(double averageRating) {
        this.averageRating = averageRating;
    }

    @Override
    public String toString() {
        return name;
    }
}
