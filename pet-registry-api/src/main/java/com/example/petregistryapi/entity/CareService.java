package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

// Called CareService because "Service" would clash with Spring's @Service annotation.
@Entity
@Table(name = "services")
public class CareService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Company company;

    private String title;
    private String description;

    @Enumerated(EnumType.STRING)          // store the name ("GROOMING"), not the number
    private ServiceType type;

    private BigDecimal price;
    private int durationMinutes;

    @Enumerated(EnumType.STRING)
    private ServiceLocation location;

    @Enumerated(EnumType.STRING)
    private ServiceStatus status;

    // A set of simple values in its own table: one row per (service, species).
    @ElementCollection
    @CollectionTable(name = "service_species", joinColumns = @JoinColumn(name = "service_id"))
    @Column(name = "species")
    @Enumerated(EnumType.STRING)
    private Set<Species> allowedSpecies = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "service_sizes", joinColumns = @JoinColumn(name = "service_id"))
    @Column(name = "size")
    @Enumerated(EnumType.STRING)
    private Set<PetSize> allowedSizes = new HashSet<>();

    // The caretakers assigned to this service (requirement 7): one row per pair in service_caretakers.
    // Empty = any caretaker of the company may do it.
    @ManyToMany
    @JoinTable(name = "service_caretakers",
            joinColumns = @JoinColumn(name = "service_id"),
            inverseJoinColumns = @JoinColumn(name = "caretaker_id"))
    private Set<Caretaker> caretakers = new HashSet<>();

    // May this caretaker do the service? Yes if nobody is assigned, or he is one of the assigned.
    public boolean canBeDoneBy(Caretaker caretaker) {
        return caretaker != null
                && (caretakers.isEmpty() || caretakers.stream().anyMatch(c -> c.getId().equals(caretaker.getId())));
    }

    public Set<Caretaker> getCaretakers() { return caretakers; }

    // Can this service be booked for this pet?
    public boolean accepts(Pet pet) {
        return allowedSpecies.contains(pet.getSpecies()) && allowedSizes.contains(pet.getSize());
    }

    public void setCompany(Company company) { this.company = company; }
    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setType(ServiceType type) { this.type = type; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public void setLocation(ServiceLocation location) { this.location = location; }
    public void setStatus(ServiceStatus status) { this.status = status; }

    public Integer getId() { return id; }
    public Company getCompany() { return company; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public ServiceType getType() { return type; }
    public BigDecimal getPrice() { return price; }
    public int getDurationMinutes() { return durationMinutes; }
    public ServiceLocation getLocation() { return location; }
    public ServiceStatus getStatus() { return status; }
    public Set<Species> getAllowedSpecies() { return allowedSpecies; }
    public Set<PetSize> getAllowedSizes() { return allowedSizes; }
}
