package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.TimeOff;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TimeOffRepository extends JpaRepository<TimeOff, Integer> {

    List<TimeOff> findByCaretakerIdOrderByFromAsc(Integer caretakerId);

    List<TimeOff> findByCompanyIdOrderByFromAsc(Integer companyId);
}
