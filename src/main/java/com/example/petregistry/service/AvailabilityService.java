package com.example.petregistry.service;

import com.example.petregistry.model.Caretaker;
import com.example.petregistry.model.Service;
import com.example.petregistry.model.ServiceType;
import com.example.petregistry.model.TimeOff;
import com.example.petregistry.model.WorkBreak;
import com.example.petregistry.model.WorkHours;
import com.example.petregistry.repo.Repositories;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Is a caretaker free for a service at a given time? (requirement 8)
 * The SAME rules as AvailabilityService in the REST API, so a booking refused on the phone
 * is also refused on the desktop:
 *   1. the caretaker is not blocked, works for the service's company and may do this service
 *      (he is assigned to it, or nobody is assigned);
 *   2. the visit does not touch a time off period (of the caretaker or of the whole company);
 *   3. a normal visit is inside the working hours of that weekday, does not cross a break and ends the same day
 *      (BOARDING lasts whole days, so for it only rules 2 and 4 count);
 *   4. fewer active reservations at that time than the caretaker's "max animals at the same time".
 * A caretaker with no working hours saved works 08:00-20:00 every day (the default of the API).
 */
public class AvailabilityService {

    static final LocalTime DEFAULT_START = LocalTime.of(8, 0);
    static final LocalTime DEFAULT_END = LocalTime.of(20, 0);

    /**
     * @param ignoreReservationId the reservation being edited (it must not count as "busy" with itself), or null
     */
    public boolean isFree(Service service, Caretaker caretaker, LocalDateTime start, Integer ignoreReservationId) {
        if (caretaker.isBlocked() || caretaker.getCompany() == null || service.getCompany() == null
                || caretaker.getCompany().getId() != service.getCompany().getId()
                || !service.canBeDoneBy(caretaker)) {      // not assigned to this service (requirement 7)
            return false;
        }
        LocalDateTime end = start.plusMinutes(service.getDurationMinutes());

        // 2. time off: two periods overlap when each one starts before the other ends
        List<TimeOff> timeOff = new ArrayList<>(Repositories.calendar().timeOffOfCaretaker(caretaker.getId()));
        timeOff.addAll(Repositories.calendar().timeOffOfCompany(caretaker.getCompany().getId()));
        for (TimeOff off : timeOff) {
            if (start.isBefore(off.getTo()) && end.isAfter(off.getFrom())) {
                return false;
            }
        }

        // 3. working hours and breaks
        if (service.getType() != ServiceType.BOARDING) {
            if (!start.toLocalDate().equals(end.toLocalDate())) {
                return false;       // a normal visit must finish on the same day
            }
            int day = start.getDayOfWeek().getValue();      // 1 = Monday ... 7 = Sunday
            LocalTime from = start.toLocalTime();
            LocalTime to = end.toLocalTime();
            if (!insideWorkingHours(caretaker, day, from, to)) {
                return false;
            }
            for (WorkBreak b : Repositories.calendar().breaks(caretaker.getId())) {
                boolean thatDay = b.getDayOfWeek() == null || b.getDayOfWeek() == day;   // null = every day
                if (thatDay && from.isBefore(b.getEndTime()) && to.isAfter(b.getStartTime())) {
                    return false;
                }
            }
        }

        // 4. how many animals the caretaker already looks after at that time
        int busy = Repositories.reservations().countOverlapping(caretaker.getId(), start, end, ignoreReservationId);
        return busy < caretaker.getMaxAnimals();
    }

    /** Is ANY caretaker of the service's company free then? Used when the booking has no caretaker yet. */
    public boolean anyoneFree(Service service, LocalDateTime start, Integer ignoreReservationId) {
        if (service.getCompany() == null) {
            return false;
        }
        for (Caretaker caretaker : Repositories.users().findCaretakers(service.getCompany().getId())) {
            if (isFree(service, caretaker, start, ignoreReservationId)) {
                return true;
            }
        }
        return false;
    }

    private static boolean insideWorkingHours(Caretaker caretaker, int day, LocalTime from, LocalTime to) {
        List<WorkHours> hours = Repositories.calendar().workHours(caretaker.getId());
        if (hours.isEmpty()) {
            return !from.isBefore(DEFAULT_START) && !to.isAfter(DEFAULT_END);
        }
        for (WorkHours h : hours) {
            if (h.getDayOfWeek() == day && !from.isBefore(h.getStartTime()) && !to.isAfter(h.getEndTime())) {
                return true;
            }
        }
        return false;
    }
}
