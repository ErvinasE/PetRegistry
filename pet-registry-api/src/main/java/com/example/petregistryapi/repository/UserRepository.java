package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

// Searches every role. Spring builds each query from the method name.
public interface UserRepository extends JpaRepository<User, Integer> {

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    // "...AndIdNot": somebody else has it (used on update)
    boolean existsByUsernameAndIdNot(String username, Integer id);

    boolean existsByEmailAndIdNot(String email, Integer id);
}
