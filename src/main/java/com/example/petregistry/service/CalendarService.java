package com.example.petregistry.service;

import com.example.petregistry.model.Caretaker;
import com.example.petregistry.model.Company;
import com.example.petregistry.model.TimeOff;
import com.example.petregistry.model.TimeOffKind;
import com.example.petregistry.model.WorkBreak;
import com.example.petregistry.model.WorkHours;
import com.example.petregistry.repo.Repositories;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.example.petregistry.service.Checks.throwIfAny;

/**
 * Working hours, breaks, time off and "how many animals at the same time" (requirement 8).
 * An administrator edits every caretaker. A manager edits only the caretakers and the time off of his own company.
 * Database only. The REST API reads the same tables to refuse a booking in a closed hour.
 */
public class CalendarService {

    public List<Caretaker> caretakers() {
        return new UserService().findCaretakers(null);   // a manager already gets only his own company's caretakers
    }

    public List<WorkHours> workHours(Caretaker caretaker) {
        return Repositories.calendar().workHours(caretaker.getId());
    }

    public List<WorkBreak> breaks(Caretaker caretaker) {
        return Repositories.calendar().breaks(caretaker.getId());
    }

    public List<TimeOff> timeOff(Caretaker caretaker) {
        return Repositories.calendar().timeOffOfCaretaker(caretaker.getId());
    }

    public List<TimeOff> companyTimeOff(Company company) {
        CurrentUser.requireCompany(company);
        return Repositories.calendar().timeOffOfCompany(company.getId());
    }

    /** Replaces ALL working intervals of the caretaker. An empty list = "no saved hours" (the program then assumes 08:00–20:00). */
    public void setWorkHours(Caretaker caretaker, List<WorkHours> items) {
        requireManaged(caretaker);
        Map<String, String> errors = new LinkedHashMap<>();
        for (int i = 0; i < items.size(); i++) {
            WorkHours item = items.get(i);
            if (!item.getStartTime().isBefore(item.getEndTime())) {
                errors.put("hours" + i, item + ": pabaiga turi būti vėlesnė už pradžią");
            }
            for (int j = 0; j < i; j++) {
                WorkHours other = items.get(j);
                if (other.getDayOfWeek() == item.getDayOfWeek() && item.getStartTime().isBefore(other.getEndTime())
                        && other.getStartTime().isBefore(item.getEndTime())) {
                    errors.put("overlap" + i, "Tos pačios dienos darbo intervalai kertasi: " + other + " ir " + item);
                }
            }
        }
        throwIfAny(errors);
        Repositories.calendar().replaceWorkHours(caretaker.getId(), items);
    }

    /** Replaces ALL breaks of the caretaker. */
    public void setBreaks(Caretaker caretaker, List<WorkBreak> items) {
        requireManaged(caretaker);
        Map<String, String> errors = new LinkedHashMap<>();
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).getStartTime().isBefore(items.get(i).getEndTime())) {
                errors.put("break" + i, items.get(i) + ": pabaiga turi būti vėlesnė už pradžią");
            }
        }
        throwIfAny(errors);
        Repositories.calendar().replaceBreaks(caretaker.getId(), items);
    }

    /** The most animals at the same time, 1–50. */
    public void setCapacity(Caretaker caretaker, int value) {
        requireManaged(caretaker);
        if (value < 1 || value > 50) {
            throw new BusinessRuleException("Gyvūnų skaičius turi būti nuo 1 iki 50");
        }
        caretaker.setMaxConcurrentAnimals(value);
        Repositories.users().update(caretaker);
    }

    public TimeOff addTimeOff(Caretaker caretaker, LocalDateTime from, LocalDateTime to, TimeOffKind kind, String note) {
        requireManaged(caretaker);
        TimeOff off = new TimeOff();
        off.setCaretaker(caretaker);
        return saveTimeOff(off, from, to, kind, note);
    }

    public TimeOff addCompanyTimeOff(Company company, LocalDateTime from, LocalDateTime to, TimeOffKind kind, String note) {
        CurrentUser.requireCompany(company);
        TimeOff off = new TimeOff();
        off.setCompany(company);
        return saveTimeOff(off, from, to, kind, note);
    }

    public void deleteTimeOff(TimeOff off) {
        if (off.getCaretaker() != null) {
            requireManaged(off.getCaretaker());
        } else {
            CurrentUser.requireCompany(off.getCompany());
        }
        Repositories.calendar().deleteTimeOff(off.getId());
    }

    // ----------------------------------------------------------------- helpers

    private static TimeOff saveTimeOff(TimeOff off, LocalDateTime from, LocalDateTime to, TimeOffKind kind, String note) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (from == null || to == null) {
            errors.put("period", "Pasirinkite pradžios ir pabaigos laiką");
        } else if (!from.isBefore(to)) {
            errors.put("to", "Pabaiga turi būti vėlesnė už pradžią");
        }
        if (kind == null) {
            errors.put("kind", "Pasirinkite rūšį");
        }
        throwIfAny(errors);
        off.setFrom(from);
        off.setTo(to);
        off.setKind(kind);
        off.setNote(note == null || note.isBlank() ? null : note.trim());
        return Repositories.calendar().saveTimeOff(off);
    }

    private static void requireManaged(Caretaker caretaker) {
        CurrentUser.requireCompany(caretaker.getCompany());
    }

    /** For the screen: "09:00" typed by the user → LocalTime, or null if it is not a time. */
    public static LocalTime parseTime(String text) {
        try {
            return LocalTime.parse(text.trim());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** All days Monday–Sunday as numbers 1–7, for the screen. */
    public static List<Integer> days() {
        List<Integer> days = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            days.add(day);
        }
        return days;
    }
}
