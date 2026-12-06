package com.example.petregistry.model;

import jakarta.persistence.*;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** One working interval of a caretaker on one weekday (1 = Monday ... 7 = Sunday). A day can have several. */
@Entity
@Table(name = "work_hours")
public class WorkHours extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "caretaker_id")
    private Caretaker caretaker;

    private int dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;

    public WorkHours() {
    }

    public WorkHours(Caretaker caretaker, int dayOfWeek, LocalTime startTime, LocalTime endTime) {
        this.caretaker = caretaker;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public Caretaker getCaretaker() {
        return caretaker;
    }

    public int getDayOfWeek() {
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
        return Weekdays.name(dayOfWeek) + " " + startTime + "–" + endTime;
    }

    /** Lithuanian weekday names for the screens. */
    public static final class Weekdays {
        private static final String[] NAMES = {"Pirmadienis", "Antradienis", "Trečiadienis", "Ketvirtadienis",
                "Penktadienis", "Šeštadienis", "Sekmadienis"};

        private Weekdays() {
        }

        public static String name(int day) {
            return NAMES[DayOfWeek.of(day).getValue() - 1];
        }
    }
}
