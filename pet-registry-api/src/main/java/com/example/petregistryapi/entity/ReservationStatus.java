package com.example.petregistryapi.entity;

// The allowed status changes. Same table as the desktop app.
public enum ReservationStatus {
    PENDING, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED, REJECTED;

    public boolean canTransitionTo(ReservationStatus target) {
        return switch (this) {
            case PENDING -> target == CONFIRMED || target == REJECTED || target == CANCELLED;
            case CONFIRMED -> target == IN_PROGRESS || target == CANCELLED;
            case IN_PROGRESS -> target == COMPLETED;
            case COMPLETED, CANCELLED, REJECTED -> false;
        };
    }
}
