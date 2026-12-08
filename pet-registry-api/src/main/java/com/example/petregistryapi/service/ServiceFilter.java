package com.example.petregistryapi.service;

import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.ServiceLocation;
import com.example.petregistryapi.entity.ServiceStatus;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.Species;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

// Everything a client can ask in the service search (requirement 6). A null value = "don't filter".
//   minRating: the provider's average rating (company reviews + reviews of its caretakers), 1-5
//   date (+ time): the service has a free time that day (that exact time)
//   lat + lng (+ maxDistanceKm): distance from the client to the company, in km
//   sort: title (default) | price | distance | rating | popularity.   dir: asc | desc (each sort has a usual default)
public record ServiceFilter(ServiceType type, Integer companyId, BigDecimal minPrice, BigDecimal maxPrice,
                            String title, Integer minDuration, Integer maxDuration, ServiceLocation location,
                            ServiceStatus status, Species species, PetSize size, String city,
                            Double minRating, LocalDate date, LocalTime time,
                            Double lat, Double lng, Double maxDistanceKm,
                            String sort, String dir) {
}
