package com.example.petregistryapi.dto;

// Somebody (or a company) that an author may review in a reservation. userId or companyId is filled.
public record ReviewTargetResponse(Integer userId, Integer companyId, String name) {
}
