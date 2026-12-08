package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.time.LocalTime;

// One working interval of a caretaker on one weekday (1 = Monday ... 7 = Sunday). A day may have several.
@Entity
@Table(name = "work_hours")
public class WorkHours {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer caretakerId;
    private Integer dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;

    public WorkHours() {
    }

    public WorkHours(Integer caretakerId, Integer dayOfWeek, LocalTime startTime, LocalTime endTime) {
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
