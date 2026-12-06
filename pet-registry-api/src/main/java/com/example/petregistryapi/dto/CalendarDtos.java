package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.ReservationStatus;
import com.example.petregistryapi.entity.TimeOffKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

// All the small request / response shapes of the calendar (requirement 8) in one file.
public final class CalendarDtos {

    private CalendarDtos() {
    }

    // One working interval. dayOfWeek: 1 = Monday ... 7 = Sunday. Times look like "09:00".
    public record WorkHoursItem(
            @NotNull(message = "Nurodykite savaitės dieną") @Min(value = 1, message = "Diena 1–7") @Max(value = 7, message = "Diena 1–7")
            Integer dayOfWeek,
            @NotNull(message = "Nurodykite pradžios laiką") LocalTime startTime,
            @NotNull(message = "Nurodykite pabaigos laiką") LocalTime endTime) {
    }

    // A break. dayOfWeek null = every day.
    public record BreakItem(
            @Min(value = 1, message = "Diena 1–7") @Max(value = 7, message = "Diena 1–7") Integer dayOfWeek,
            @NotNull(message = "Nurodykite pradžios laiką") LocalTime startTime,
            @NotNull(message = "Nurodykite pabaigos laiką") LocalTime endTime) {
    }

    public record WorkHoursRequest(@NotNull(message = "Nurodykite sąrašą") @Valid List<WorkHoursItem> items) {
    }

    public record BreaksRequest(@NotNull(message = "Nurodykite sąrašą") @Valid List<BreakItem> items) {
    }

    public record TimeOffRequest(
            @NotNull(message = "Nurodykite pradžią") LocalDateTime from,
            @NotNull(message = "Nurodykite pabaigą") LocalDateTime to,
            @NotNull(message = "Pasirinkite rūšį") TimeOffKind kind,
            @Size(max = 200, message = "Pastaba per ilga (daugiausia 200 simbolių)") String note) {
    }

    public record TimeOffResponse(Integer id, Integer caretakerId, Integer companyId, LocalDateTime from,
                                  LocalDateTime to, TimeOffKind kind, String note) {
    }

    // Everything a caretaker (or the manager) edits. usesDefaultHours = no rows saved, so 08:00-20:00 every day applies.
    public record CalendarResponse(Integer caretakerId, int maxConcurrentAnimals, boolean usesDefaultHours,
                                   List<WorkHoursItem> workHours, List<BreakItem> breaks,
                                   List<TimeOffResponse> timeOff) {
    }

    // One free start time of a service. caretakerIds = who could do it then.
    public record FreeSlot(LocalDateTime start, LocalDateTime end, List<Integer> caretakerIds) {
    }

    public record DayReservation(Integer id, LocalDateTime start, LocalDateTime end, ReservationStatus status,
                                 String petName, String serviceTitle) {
    }

    // One day of a caretaker: where he works, what is blocked, what is booked.
    public record DayResponse(LocalDate date, Integer caretakerId, int maxConcurrentAnimals,
                              List<WorkHoursItem> workIntervals, List<BreakItem> breaks,
                              List<TimeOffResponse> timeOff, List<DayReservation> reservations) {
    }
}
