package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Company;

// averageRating = reviews of the company itself. providerRating = together with its caretakers' reviews
// (the same number as companyRating in the service search).
public record CompanyResponse(Integer id, String name, String companyCode, String city, String address,
                              boolean active, int servicesCount, int caretakersCount, double averageRating,
                              double providerRating) {

    public static CompanyResponse from(Company c, double averageRating, double providerRating) {
        return new CompanyResponse(c.getId(), c.getName(), c.getCompanyCode(), c.getCity(), c.getAddress(),
                c.isActive(), c.getServices().size(), c.getCaretakers().size(), averageRating, providerRating);
    }
}
