package com.example.petregistry.model;

import jakarta.persistence.*;

import java.time.LocalTime;

/** A break of a caretaker (for example lunch). dayOfWeek null = every day. */
@Entity
@Table(name = "work_breaks")
public class WorkBreak extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "caretaker_id")
    private Caretaker caretaker;

    private Integer dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;

    public WorkBreak() {
    }

    public WorkBreak(Caretaker caretaker, Integer dayOfWeek, LocalTime startTime, LocalTime endTime) {
        this.caretaker = caretaker;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public Caretaker getCaretaker() {
        return caretaker;
    }

    public Integer getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    @Override
    public String toString() {
        return (dayOfWeek == null ? "Kasdien" : WorkHours.Weekdays.name(dayOfWeek)) + " " + startTime + "–" + endTime;
    }
}
