package com.example.petregistryapi.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// A vacation or "not provided" period. Exactly one of caretakerId / companyId is filled.
@Entity
@Table(name = "time_off")
public class TimeOff {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer caretakerId;
    private Integer companyId;

    @Column(name = "from_at")
    private LocalDateTime from;

    @Column(name = "to_at")
    private LocalDateTime to;

    @Enumerated(EnumType.STRING)
    private TimeOffKind kind;

    private String note;

    public Integer getId() { return id; }
    public Integer getCaretakerId() { return caretakerId; }
    public Integer getCompanyId() { return companyId; }
    public LocalDateTime getFrom() { return from; }
    public LocalDateTime getTo() { return to; }
    public TimeOffKind getKind() { return kind; }
    public String getNote() { return note; }

    public void setCaretakerId(Integer caretakerId) { this.caretakerId = caretakerId; }
    public void setCompanyId(Integer companyId) { this.companyId = companyId; }
    public void setFrom(LocalDateTime from) { this.from = from; }
    public void setTo(LocalDateTime to) { this.to = to; }
    public void setKind(TimeOffKind kind) { this.kind = kind; }
    public void setNote(String note) { this.note = note; }
}
