package com.example.petregistry.model;

/** Why a caretaker or a company does not work in a period. */
public enum TimeOffKind {
    VACATION("Atostogos"),
    UNAVAILABLE("Paslaugos neteikiamos");

    private final String label;

    TimeOffKind(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
