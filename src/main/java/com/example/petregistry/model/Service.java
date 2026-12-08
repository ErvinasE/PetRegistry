package com.example.petregistry.model;

import jakarta.persistence.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.Formula;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "services")
public class Service extends BaseEntity {
    private String title;
    private String description;
    @Enumerated(EnumType.STRING)
    private ServiceType type;
    private BigDecimal price;
    private int durationMinutes;
    @Enumerated(EnumType.STRING)
    private ServiceLocation location;

    @Enumerated(EnumType.STRING)
    private ServiceStatus status = ServiceStatus.ACTIVE;

    // One row per value in the tables service_species and service_sizes
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "service_species", joinColumns = @JoinColumn(name = "service_id"))
    @Column(name = "species")
    @Enumerated(EnumType.STRING)
    private Set<Species> allowedSpecies = EnumSet.noneOf(Species.class);

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "service_sizes", joinColumns = @JoinColumn(name = "service_id"))
    @Column(name = "size")
    @Enumerated(EnumType.STRING)
    private Set<PetSize> allowedSizes = EnumSet.noneOf(PetSize.class);

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_id")
    private Company company;

    // The caretakers assigned to this service (requirement 7), one row per pair in service_caretakers.
    // Empty = any caretaker of the company may do it.
    @ManyToMany(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @JoinTable(name = "service_caretakers",
            joinColumns = @JoinColumn(name = "service_id"),
            inverseJoinColumns = @JoinColumn(name = "caretaker_id"))
    private Set<Caretaker> caretakers = new HashSet<>();

    /** Basic guard only. The 0-10 000 range rule lives in ServiceService.validate(). */
    public void changePrice(BigDecimal newPrice) {
        if (newPrice == null || newPrice.signum() < 0) {
            throw new IllegalArgumentException("Kaina negali būti tuščia ar neigiama");
        }
        this.price = newPrice;
    }

    public void setTemporarilyUnavailable(boolean flag) {
        if (status == ServiceStatus.INACTIVE) {
            throw new IllegalStateException("Neaktyvios paslaugos būsenos keisti negalima");
        }
        status = flag ? ServiceStatus.TEMPORARILY_UNAVAILABLE : ServiceStatus.ACTIVE;
    }

    public void deactivate() {
        status = ServiceStatus.INACTIVE;
    }

    public boolean accepts(Pet pet) {
        return pet != null
                && allowedSpecies.contains(pet.getSpecies())
                && allowedSizes.contains(pet.getSize());
    }

    /** May this caretaker do the service? Yes if nobody is assigned (then all of the company may) or he is assigned. */
    public boolean canBeDoneBy(Caretaker caretaker) {
        return caretaker != null
                && (caretakers.isEmpty() || caretakers.stream().anyMatch(c -> c.getId() == caretaker.getId()));
    }

    public Set<Caretaker> getCaretakers() {
        return caretakers;
    }

    public void setCaretakers(Set<Caretaker> caretakers) {
        this.caretakers = new HashSet<>(caretakers);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ServiceType getType() {
        return type;
    }

    public void setType(ServiceType type) {
        this.type = type;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public ServiceLocation getLocation() {
        return location;
    }

    public void setLocation(ServiceLocation location) {
        this.location = location;
    }

    public ServiceStatus getStatus() {
        return status;
    }

    public void setStatus(ServiceStatus status) {
        this.status = status;
    }

    public Set<Species> getAllowedSpecies() {
        return Collections.unmodifiableSet(allowedSpecies);
    }

    public void setAllowedSpecies(Set<Species> species) {
        allowedSpecies.clear();
        allowedSpecies.addAll(species);
    }

    public Set<PetSize> getAllowedSizes() {
        return Collections.unmodifiableSet(allowedSizes);
    }

    public void setAllowedSizes(Set<PetSize> sizes) {
        allowedSizes.clear();
        allowedSizes.addAll(sizes);
    }

    public Company getCompany() {
        return company;
    }

    /** Package-private: call company.addService / removeService so both sides stay in sync. */
    /**
     * Copies everything from another Service object (same row, older copy) into this one.
     * The repository uses it on the object that Hibernate loaded: the two sets are changed with the smallest
     * possible edit (remove what is gone, add what is new), so only the rows that really changed are written.
     */
    public void copyStateFrom(Service other) {
        title = other.title;
        description = other.description;
        type = other.type;
        price = other.price;
        durationMinutes = other.durationMinutes;
        location = other.location;
        status = other.status;
        company = other.company;
        allowedSpecies.removeIf(value -> !other.allowedSpecies.contains(value));
        allowedSpecies.addAll(other.allowedSpecies);
        allowedSizes.removeIf(value -> !other.allowedSizes.contains(value));
        allowedSizes.addAll(other.allowedSizes);
        // the same way for the assigned caretakers: equals() compares ids, so old and new objects match
        caretakers.removeIf(caretaker -> !other.caretakers.contains(caretaker));
        caretakers.addAll(other.caretakers);
    }

    void setCompany(Company company) {
        this.company = company;
    }

    @Override
    public String toString() {
        return title;
    }
}
