package com.example.petregistryapi.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "companies")
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String name;
    private String companyCode;
    private String city;
    private String address;
    private boolean active;
    private Double latitude;      // optional, for the distance search
    private Double longitude;

    // The other side of Caretaker.company. No new column: used only for reading.
    @OneToMany(mappedBy = "company")
    private List<Caretaker> caretakers = new ArrayList<>();

    // The other side of CareService.company. No new column: used only for reading.
    @OneToMany(mappedBy = "company")
    private List<CareService> services = new ArrayList<>();

    public Integer getId() { return id; }
    public String getName() { return name; }
    public String getCompanyCode() { return companyCode; }
    public String getCity() { return city; }
    public String getAddress() { return address; }
    public boolean isActive() { return active; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public List<Caretaker> getCaretakers() { return caretakers; }
    public List<CareService> getServices() { return services; }

    public void setName(String name) { this.name = name; }
    public void setCompanyCode(String companyCode) { this.companyCode = companyCode; }
    public void setCity(String city) { this.city = city; }
    public void setAddress(String address) { this.address = address; }
    public void setActive(boolean active) { this.active = active; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
}
