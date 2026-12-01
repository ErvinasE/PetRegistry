package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.CareService;
import org.springframework.data.jpa.repository.JpaRepository;

// Spring writes the class for this interface at startup: findById, findAll, save, delete, count...
public interface CareServiceRepository extends JpaRepository<CareService, Integer> {
}
