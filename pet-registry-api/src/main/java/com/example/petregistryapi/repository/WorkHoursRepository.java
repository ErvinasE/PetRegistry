package com.example.petregistryapi.repository;

import com.example.petregistryapi.entity.WorkHours;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkHoursRepository extends JpaRepository<WorkHours, Integer> {

    List<WorkHours> findByCaretakerIdOrderByDayOfWeekAscStartTimeAsc(Integer caretakerId);

    void deleteByCaretakerId(Integer caretakerId);
}
