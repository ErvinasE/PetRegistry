package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.WorkBreak;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkBreakRepository extends JpaRepository<WorkBreak, Integer> {

    List<WorkBreak> findByCaretakerIdOrderByDayOfWeekAscStartTimeAsc(Integer caretakerId);

    void deleteByCaretakerId(Integer caretakerId);
}
