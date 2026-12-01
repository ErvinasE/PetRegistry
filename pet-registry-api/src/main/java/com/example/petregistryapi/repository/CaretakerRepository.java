package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Caretaker;
import org.springframework.data.jpa.repository.JpaRepository;

// Spring writes the class for this interface at startup: findById, findAll, save, delete, count...
public interface CaretakerRepository extends JpaRepository<Caretaker, Integer> {
}
