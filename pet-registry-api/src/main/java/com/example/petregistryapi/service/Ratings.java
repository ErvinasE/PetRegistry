package com.example.petregistryapi.service;

import com.example.petregistryapi.repository.ReviewRepository;
import org.springframework.stereotype.Component;

// Average rating of a user or a company: the average of its ACTIVE reviews, 0 when there are none.
// The desktop app keeps this number in memory; here it is calculated by the database when needed.
@Component
public class Ratings {

    private final ReviewRepository reviewRepository;

    public Ratings(ReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    public double forUser(Integer userId) {
        Double average = reviewRepository.averageForUser(userId);
        return average == null ? 0 : average;
    }

    public double forCompany(Integer companyId) {
        Double average = reviewRepository.averageForCompany(companyId);
        return average == null ? 0 : average;
    }
}
