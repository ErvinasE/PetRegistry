package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

// Searches every role. Spring builds each query from the method name.
public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    // "...AndIdNot": somebody else has it (used on update)
    boolean existsByUsernameAndIdNot(String username, Integer id);

    boolean existsByEmailAndIdNot(String email, Integer id);

    // The delete rule of a company: it may not have managers
    @Query("SELECT COUNT(m) FROM CompanyManager m WHERE m.company.id = :companyId")
    long countManagersOf(@Param("companyId") Integer companyId);

    // The managers of a company (they take part in the chats of its reservations)
    @Query("SELECT m FROM CompanyManager m WHERE m.company.id = :companyId")
    java.util.List<com.example.petregistryapi.entity.CompanyManager> findManagersOf(@Param("companyId") Integer companyId);
}
