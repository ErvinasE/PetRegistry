package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// Searches every role. Spring builds each query from the method name.
public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    // "...AndIdNot": somebody else has it (used on update)
    boolean existsByUsernameAndIdNot(String username, Integer id);

    boolean existsByEmailAndIdNot(String email, Integer id);
}
