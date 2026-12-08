package com.example.petregistry.repo;

import com.example.petregistry.model.Service;
import com.example.petregistry.model.ServiceLocation;
import com.example.petregistry.model.ServiceStatus;
import com.example.petregistry.model.ServiceType;

import java.math.BigDecimal;
import java.util.List;

public interface ServiceRepository extends Repository<Service> {

    /**
     * Filtered list for the Services tab. A null argument means "don't filter by this".
     *
     * @param type      exact service type
     * @param companyId id of the company that offers it
     * @param minPrice  price at least this (inclusive)
     * @param maxPrice  price at most this (inclusive)
     * @param title       part of the title, case-insensitive (null or blank = no filter)
     * @param minDuration duration in minutes at least this (inclusive)
     * @param maxDuration duration in minutes at most this (inclusive)
     * @param location    exact location
     * @param status      exact status
     */
    List<Service> search(ServiceType type, Integer companyId, BigDecimal minPrice, BigDecimal maxPrice,
                         String title, Integer minDuration, Integer maxDuration,
                         ServiceLocation location, ServiceStatus status);

    /**
     * Removes the caretaker from the services of companies he does not work for any more
     * (call it after his company changed). His services in his current company stay.
     */
    void removeCaretakerFromOtherCompanies(int caretakerId);
}
