package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

// Spring writes the class for this interface at startup: findById, findAll, save, delete, count...
public interface UserRepository extends JpaRepository<User, Integer> {
}
