package com.example.petregistry.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A vacation or "not provided" period of one caretaker, or of a whole company (exactly one of the two is set). */
@Entity
@Table(name = "time_off")
public class TimeOff extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "caretaker_id")
    private Caretaker caretaker;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(name = "from_at")
    private LocalDateTime from;

    @Column(name = "to_at")
    private LocalDateTime to;

    @Enumerated(EnumType.STRING)
    private TimeOffKind kind;

    private String note;

    public Caretaker getCaretaker() {
        return caretaker;
    }

    public void setCaretaker(Caretaker caretaker) {
        this.caretaker = caretaker;
    }

    public Company getCompany() {
        return company;
    }

    public void setCompany(Company company) {
        this.company = company;
    }

    public LocalDateTime getFrom() {
        return from;
    }

    public void setFrom(LocalDateTime from) {
        this.from = from;
    }

    public LocalDateTime getTo() {
        return to;
    }

    public void setTo(LocalDateTime to) {
        this.to = to;
    }

    public TimeOffKind getKind() {
        return kind;
    }

    public void setKind(TimeOffKind kind) {
        this.kind = kind;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    @Override
    public String toString() {
        return kind + ": " + from + " – " + to;
    }
}
