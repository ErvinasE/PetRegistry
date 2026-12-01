package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.Caretaker;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CaretakerRepository extends JpaRepository<Caretaker, Integer> {

    @Query("""
           SELECT c FROM Caretaker c
           WHERE (:text IS NULL
                  OR LOWER(c.firstName) LIKE LOWER(CONCAT('%', :text, '%'))
                  OR LOWER(c.lastName)  LIKE LOWER(CONCAT('%', :text, '%'))
                  OR LOWER(c.email)     LIKE LOWER(CONCAT('%', :text, '%')))
             AND (:companyId IS NULL OR c.company.id = :companyId)
           ORDER BY c.lastName, c.firstName""")
    List<Caretaker> search(@Param("text") String text, @Param("companyId") Integer companyId);
}
