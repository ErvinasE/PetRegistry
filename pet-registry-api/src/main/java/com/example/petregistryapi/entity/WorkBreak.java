package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.time.LocalTime;

// A break of a caretaker (for example lunch). dayOfWeek null = every day.
@Entity
@Table(name = "work_breaks")
public class WorkBreak {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer caretakerId;
    private Integer dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;

    public WorkBreak() {
    }

    public WorkBreak(Integer caretakerId, Integer dayOfWeek, LocalTime startTime, LocalTime endTime) {
        this.caretakerId = caretakerId;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public Integer getId() { return id; }
    public Integer getCaretakerId() { return caretakerId; }
    public Integer getDayOfWeek() { return dayOfWeek; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
}
