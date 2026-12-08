package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.CalendarDtos.FreeSlot;
import com.example.petregistryapi.entity.CareService;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.ReservationStatus;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.TimeOff;
import com.example.petregistryapi.entity.WorkBreak;
import com.example.petregistryapi.entity.WorkHours;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.repository.TimeOffRepository;
import com.example.petregistryapi.repository.WorkBreakRepository;
import com.example.petregistryapi.repository.WorkHoursRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.Map;

// The calendar rules (requirement 8). A start time is FREE for a caretaker when:
//   1. the caretaker is not blocked and works for the company of the service,
//   2. neither he nor his company has a time-off (vacation, "not provided") that overlaps the visit,
//   3. the whole visit is inside one working interval of that weekday and touches no break,
//   4. fewer than "max concurrent animals" other reservations overlap the visit.
// A BOARDING visit (one day or longer, the animal stays overnight) skips rule 3: only time off and capacity count.
// A caretaker with no saved working hours works 08:00-20:00 every day.
@Service
@Transactional(readOnly = true)
public class AvailabilityService {

    static final LocalTime DEFAULT_START = LocalTime.of(8, 0);
    static final LocalTime DEFAULT_END = LocalTime.of(20, 0);
    static final int STEP_MINUTES = 30;
    static final List<ReservationStatus> ACTIVE =
            List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED, ReservationStatus.IN_PROGRESS);

    private final WorkHoursRepository hoursRepository;
    private final WorkBreakRepository breakRepository;
    private final TimeOffRepository timeOffRepository;
    private final ReservationRepository reservationRepository;

    public AvailabilityService(WorkHoursRepository hoursRepository, WorkBreakRepository breakRepository,
                               TimeOffRepository timeOffRepository, ReservationRepository reservationRepository) {
        this.hoursRepository = hoursRepository;
        this.breakRepository = breakRepository;
        this.timeOffRepository = timeOffRepository;
        this.reservationRepository = reservationRepository;
    }

    // What is loaded once per caretaker, so one search does not repeat the same queries for every time slot.
    private record Schedule(List<WorkHours> hours, boolean defaultHours, List<WorkBreak> breaks,
                            List<TimeOff> timeOff) {
    }

    private Schedule load(Caretaker caretaker) {
        List<WorkHours> hours = hoursRepository.findByCaretakerIdOrderByDayOfWeekAscStartTimeAsc(caretaker.getId());
        boolean defaults = hours.isEmpty();
        if (defaults) {
            hours = new ArrayList<>();
            for (int day = 1; day <= 7; day++) {
                hours.add(new WorkHours(caretaker.getId(), day, DEFAULT_START, DEFAULT_END));
            }
        }
        List<TimeOff> timeOff = new ArrayList<>(timeOffRepository.findByCaretakerIdOrderByFromAsc(caretaker.getId()));
        if (caretaker.getCompany() != null) {
            timeOff.addAll(timeOffRepository.findByCompanyIdOrderByFromAsc(caretaker.getCompany().getId()));
        }
        return new Schedule(hours, defaults, breakRepository.findByCaretakerIdOrderByDayOfWeekAscStartTimeAsc(
                caretaker.getId()), timeOff);
    }

    // Is this start time free for this caretaker? ignoreReservationId = a reservation that is being edited.
    public boolean isFree(CareService service, Caretaker caretaker, LocalDateTime start, Integer ignoreReservationId) {
        return isFree(service, caretaker, load(caretaker), start, ignoreReservationId);
    }

    // Free for at least one caretaker of the company (a booking without a chosen caretaker)
    public boolean anyoneFree(CareService service, LocalDateTime start, Integer ignoreReservationId) {
        for (Caretaker caretaker : service.getCompany().getCaretakers()) {
            if (isFree(service, caretaker, start, ignoreReservationId)) {
                return true;
            }
        }
        return false;
    }

    // The free start times of a service on one day. caretakerId null = all caretakers of the company.
    public List<FreeSlot> freeSlots(CareService service, LocalDate date, Integer caretakerId) {
        Map<LocalDateTime, List<Integer>> byStart = new TreeMap<>();
        for (Caretaker caretaker : service.getCompany().getCaretakers()) {
            if (caretakerId != null && !caretakerId.equals(caretaker.getId())) {
                continue;
            }
            Schedule schedule = load(caretaker);
            for (LocalDateTime start : candidateStarts(service, schedule, date)) {
                if (isFree(service, caretaker, schedule, start, null)) {
                    byStart.computeIfAbsent(start, k -> new ArrayList<>()).add(caretaker.getId());
                }
            }
        }
        List<FreeSlot> slots = new ArrayList<>();
        byStart.forEach((start, ids) ->
                slots.add(new FreeSlot(start, start.plusMinutes(service.getDurationMinutes()), ids)));
        return slots;
    }

    // Is there any free time on that day (and, when "time" is given, exactly at that time)?
    public boolean hasFreeSlot(CareService service, LocalDate date, LocalTime time) {
        return freeSlots(service, date, null).stream()
                .anyMatch(slot -> time == null || slot.start().toLocalTime().equals(time));
    }

    private boolean isFree(CareService service, Caretaker caretaker, Schedule schedule, LocalDateTime start,
                           Integer ignoreReservationId) {
        if (caretaker.isBlocked() || caretaker.getCompany() == null
                || !caretaker.getCompany().getId().equals(service.getCompany().getId())
                || !service.canBeDoneBy(caretaker)) {      // not assigned to this service (requirement 7)
            return false;
        }
        LocalDateTime end = start.plusMinutes(service.getDurationMinutes());
        for (TimeOff off : schedule.timeOff()) {
            if (start.isBefore(off.getTo()) && end.isAfter(off.getFrom())) {
                return false;
            }
        }
        if (service.getType() != ServiceType.BOARDING) {
            if (!start.toLocalDate().equals(end.toLocalDate())) {
                return false;       // a normal visit must finish on the same day
            }
            int day = start.getDayOfWeek().getValue();
            LocalTime from = start.toLocalTime();
            LocalTime to = end.toLocalTime();
            boolean inside = schedule.hours().stream().anyMatch(h -> h.getDayOfWeek() == day
                    && !from.isBefore(h.getStartTime()) && !to.isAfter(h.getEndTime()));
            if (!inside) {
                return false;
            }
            for (WorkBreak b : schedule.breaks()) {
                boolean thatDay = b.getDayOfWeek() == null || b.getDayOfWeek() == day;
                if (thatDay && from.isBefore(b.getEndTime()) && to.isAfter(b.getStartTime())) {
                    return false;
                }
            }
        }
        long busy = reservationRepository.countOverlapping(caretaker.getId(), ACTIVE, start, end, ignoreReservationId);
        return busy < caretaker.getMaxAnimals();
    }

    // Possible start times on a day: every 30 minutes inside the working intervals, only in the future.
    private List<LocalDateTime> candidateStarts(CareService service, Schedule schedule, LocalDate date) {
        List<LocalDateTime> result = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        int day = date.getDayOfWeek().getValue();
        boolean boarding = service.getType() == ServiceType.BOARDING;
        for (WorkHours h : schedule.hours()) {
            if (h.getDayOfWeek() != day) {
                continue;
            }
            LocalTime t = h.getStartTime();
            while (!t.plusMinutes(boarding ? 0 : service.getDurationMinutes()).isAfter(h.getEndTime())
                    && !t.plusMinutes(boarding ? 0 : service.getDurationMinutes()).isBefore(t)) {
                LocalDateTime start = date.atTime(t);
                if (start.isAfter(now)) {
                    result.add(start);
                }
                LocalTime next = t.plusMinutes(STEP_MINUTES);
                if (next.isBefore(t)) {
                    break;      // went past midnight
                }
                t = next;
            }
        }
        return result;
    }
}
