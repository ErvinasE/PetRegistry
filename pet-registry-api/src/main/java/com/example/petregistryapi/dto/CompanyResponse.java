package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Company;

public record CompanyResponse(Integer id, String name, String companyCode, String city, String address,
                              boolean active, int servicesCount, int caretakersCount, double averageRating) {

    public static CompanyResponse from(Company c, double averageRating) {
        return new CompanyResponse(c.getId(), c.getName(), c.getCompanyCode(), c.getCity(), c.getAddress(),
                c.isActive(), c.getServices().size(), c.getCaretakers().size(), averageRating);
    }
}
