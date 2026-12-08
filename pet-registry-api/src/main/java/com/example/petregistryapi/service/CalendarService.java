package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.CalendarDtos.BreakItem;
import com.example.petregistryapi.dto.CalendarDtos.CalendarResponse;
import com.example.petregistryapi.dto.CalendarDtos.DayReservation;
import com.example.petregistryapi.dto.CalendarDtos.DayResponse;
import com.example.petregistryapi.dto.CalendarDtos.TimeOffRequest;
import com.example.petregistryapi.dto.CalendarDtos.TimeOffResponse;
import com.example.petregistryapi.dto.CalendarDtos.WorkHoursItem;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.entity.Reservation;
import com.example.petregistryapi.entity.ReservationStatus;
import com.example.petregistryapi.entity.TimeOff;
import com.example.petregistryapi.entity.WorkBreak;
import com.example.petregistryapi.entity.WorkHours;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CaretakerRepository;
import com.example.petregistryapi.repository.CompanyRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.repository.TimeOffRepository;
import com.example.petregistryapi.repository.WorkBreakRepository;
import com.example.petregistryapi.repository.WorkHoursRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Working hours, breaks, time off and the number of animals at the same time (requirement 8).
// Who may change a caretaker's calendar: an administrator, the caretaker himself, or the manager of his company.
// Company time off ("services are not provided"): an administrator or the manager of that company.
@Service
@Transactional(readOnly = true)
public class CalendarService {

    private final CaretakerRepository caretakerRepository;
    private final CompanyRepository companyRepository;
    private final WorkHoursRepository hoursRepository;
    private final WorkBreakRepository breakRepository;
    private final TimeOffRepository timeOffRepository;
    private final ReservationRepository reservationRepository;

    public CalendarService(CaretakerRepository caretakerRepository, CompanyRepository companyRepository,
                           WorkHoursRepository hoursRepository, WorkBreakRepository breakRepository,
                           TimeOffRepository timeOffRepository, ReservationRepository reservationRepository) {
        this.caretakerRepository = caretakerRepository;
        this.companyRepository = companyRepository;
        this.hoursRepository = hoursRepository;
        this.breakRepository = breakRepository;
        this.timeOffRepository = timeOffRepository;
        this.reservationRepository = reservationRepository;
    }

    // ---------------------------------------------------------------- read

    public CalendarResponse get(AuthUser actor, int caretakerId) {
        Caretaker caretaker = findManaged(actor, caretakerId);
        return toCalendar(caretaker);
    }

    // One day: the working intervals, the breaks, the time off that touches the day and the bookings.
    public DayResponse day(AuthUser actor, int caretakerId, LocalDate date) {
        Caretaker caretaker = findManaged(actor, caretakerId);
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to = from.plusDays(1);
        int day = date.getDayOfWeek().getValue();

        List<WorkHoursItem> intervals = toCalendar(caretaker).workHours().stream()
                .filter(h -> h.dayOfWeek() == day).toList();
        List<BreakItem> breaks = breakRepository.findByCaretakerIdOrderByDayOfWeekAscStartTimeAsc(caretakerId).stream()
                .filter(b -> b.getDayOfWeek() == null || b.getDayOfWeek() == day)
                .map(b -> new BreakItem(b.getDayOfWeek(), b.getStartTime(), b.getEndTime())).toList();
        List<TimeOff> offs = new ArrayList<>(timeOffRepository.findByCaretakerIdOrderByFromAsc(caretakerId));
        if (caretaker.getCompany() != null) {
            offs.addAll(timeOffRepository.findByCompanyIdOrderByFromAsc(caretaker.getCompany().getId()));
        }
        List<TimeOffResponse> timeOff = offs.stream()
                .filter(o -> o.getFrom().isBefore(to) && o.getTo().isAfter(from))
                .map(CalendarService::toResponse).toList();
        List<DayReservation> reservations = reservationRepository
                .findByCaretakerIdAndStartLessThanAndEndGreaterThanOrderByStart(caretakerId, to, from).stream()
                .filter(r -> r.getStatus() != ReservationStatus.CANCELLED && r.getStatus() != ReservationStatus.REJECTED)
                .map(CalendarService::toDayReservation).toList();
        return new DayResponse(date, caretakerId, caretaker.getMaxAnimals(), intervals, breaks, timeOff, reservations);
    }

    public List<TimeOffResponse> companyTimeOff(AuthUser actor, int companyId) {
        findCompanyManaged(actor, companyId);
        return timeOffRepository.findByCompanyIdOrderByFromAsc(companyId).stream()
                .map(CalendarService::toResponse).toList();
    }

    // ---------------------------------------------------------------- change

    // Replaces ALL working intervals of the caretaker. An empty list means "no saved hours" (the 08:00-20:00 default).
    @Transactional
    public CalendarResponse setWorkHours(AuthUser actor, int caretakerId, List<WorkHoursItem> items) {
        Caretaker caretaker = findManaged(actor, caretakerId);
        Map<String, String> errors = new LinkedHashMap<>();
        for (int i = 0; i < items.size(); i++) {
            WorkHoursItem item = items.get(i);
            if (!item.startTime().isBefore(item.endTime())) {
                errors.put("items[" + i + "].endTime", "Pabaiga turi būti vėlesnė už pradžią");
            }
            for (int j = 0; j < i; j++) {
                WorkHoursItem other = items.get(j);
                if (other.dayOfWeek().equals(item.dayOfWeek()) && item.startTime().isBefore(other.endTime())
                        && other.startTime().isBefore(item.endTime())) {
                    errors.put("items[" + i + "].startTime", "Tos pačios dienos darbo intervalai kertasi");
                }
            }
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        hoursRepository.deleteByCaretakerId(caretakerId);
        hoursRepository.flush();
        hoursRepository.saveAll(items.stream()
                .map(i -> new WorkHours(caretakerId, i.dayOfWeek(), i.startTime(), i.endTime())).toList());
        return toCalendar(caretaker);
    }

    // Replaces ALL breaks of the caretaker.
    @Transactional
    public CalendarResponse setBreaks(AuthUser actor, int caretakerId, List<BreakItem> items) {
        Caretaker caretaker = findManaged(actor, caretakerId);
        Map<String, String> errors = new LinkedHashMap<>();
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).startTime().isBefore(items.get(i).endTime())) {
                errors.put("items[" + i + "].endTime", "Pabaiga turi būti vėlesnė už pradžią");
            }
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        breakRepository.deleteByCaretakerId(caretakerId);
        breakRepository.flush();
        breakRepository.saveAll(items.stream()
                .map(i -> new WorkBreak(caretakerId, i.dayOfWeek(), i.startTime(), i.endTime())).toList());
        return toCalendar(caretaker);
    }

    // The most animals at the same time (1-50)
    @Transactional
    public CalendarResponse setCapacity(AuthUser actor, int caretakerId, int value) {
        Caretaker caretaker = findManaged(actor, caretakerId);
        if (value < 1 || value > 50) {
            throw new InvalidInputException(Map.of("value", "Gyvūnų skaičius turi būti 1–50"));
        }
        caretaker.setMaxConcurrentAnimals(value);
        return toCalendar(caretaker);
    }

    @Transactional
    public TimeOffResponse addTimeOff(AuthUser actor, int caretakerId, TimeOffRequest request) {
        findManaged(actor, caretakerId);
        checkPeriod(request);
        TimeOff off = new TimeOff();
        off.setCaretakerId(caretakerId);
        apply(off, request);
        return toResponse(timeOffRepository.save(off));
    }

    @Transactional
    public TimeOffResponse addCompanyTimeOff(AuthUser actor, int companyId, TimeOffRequest request) {
        findCompanyManaged(actor, companyId);
        checkPeriod(request);
        TimeOff off = new TimeOff();
        off.setCompanyId(companyId);
        apply(off, request);
        return toResponse(timeOffRepository.save(off));
    }

    @Transactional
    public TimeOffResponse updateTimeOff(AuthUser actor, int id, TimeOffRequest request) {
        TimeOff off = findTimeOffManaged(actor, id);
        checkPeriod(request);
        apply(off, request);
        return toResponse(off);
    }

    @Transactional
    public void deleteTimeOff(AuthUser actor, int id) {
        timeOffRepository.delete(findTimeOffManaged(actor, id));
    }

    // ---------------------------------------------------------------- helpers

    private CalendarResponse toCalendar(Caretaker caretaker) {
        int id = caretaker.getId();
        List<WorkHours> hours = hoursRepository.findByCaretakerIdOrderByDayOfWeekAscStartTimeAsc(id);
        boolean defaults = hours.isEmpty();
        List<WorkHoursItem> items = new ArrayList<>();
        if (defaults) {
            for (int day = 1; day <= 7; day++) {
                items.add(new WorkHoursItem(day, AvailabilityService.DEFAULT_START, AvailabilityService.DEFAULT_END));
            }
        } else {
            hours.forEach(h -> items.add(new WorkHoursItem(h.getDayOfWeek(), h.getStartTime(), h.getEndTime())));
        }
        List<BreakItem> breaks = breakRepository.findByCaretakerIdOrderByDayOfWeekAscStartTimeAsc(id).stream()
                .map(b -> new BreakItem(b.getDayOfWeek(), b.getStartTime(), b.getEndTime())).toList();
        List<TimeOffResponse> timeOff = timeOffRepository.findByCaretakerIdOrderByFromAsc(id).stream()
                .map(CalendarService::toResponse).toList();
        return new CalendarResponse(id, caretaker.getMaxAnimals(), defaults, items, breaks, timeOff);
    }

    private static TimeOffResponse toResponse(TimeOff o) {
        return new TimeOffResponse(o.getId(), o.getCaretakerId(), o.getCompanyId(), o.getFrom(), o.getTo(),
                o.getKind(), o.getNote());
    }

    private static DayReservation toDayReservation(Reservation r) {
        return new DayReservation(r.getId(), r.getStart(), r.getEnd(), r.getStatus(), r.getPet().getName(),
                r.getService().getTitle());
    }

    private static void apply(TimeOff off, TimeOffRequest request) {
        off.setFrom(request.from());
        off.setTo(request.to());
        off.setKind(request.kind());
        off.setNote(UserRules.blankToNull(request.note()));
    }

    private static void checkPeriod(TimeOffRequest request) {
        if (!request.from().isBefore(request.to())) {
            throw new InvalidInputException(Map.of("to", "Pabaiga turi būti vėlesnė už pradžią"));
        }
    }

    // The caretaker, if the caller may manage his calendar. Others: 403 (a caretaker's schedule is not public).
    private Caretaker findManaged(AuthUser actor, int caretakerId) {
        Caretaker caretaker = caretakerRepository.findById(caretakerId)
                .orElseThrow(() -> new NotFoundException("Prižiūrėtojas nerastas: " + caretakerId));
        Company company = caretaker.getCompany();
        boolean allowed = actor.isAdmin() || actor.id() == caretakerId
                || (company != null && actor.managesCompany(company.getId()));
        if (!allowed) {
            throw new ForbiddenException("Šio prižiūrėtojo kalendoriaus tvarkyti negalite");
        }
        return caretaker;
    }

    private Company findCompanyManaged(AuthUser actor, int companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new NotFoundException("Įmonė nerasta: " + companyId));
        if (!actor.isAdmin() && !actor.managesCompany(companyId)) {
            throw new ForbiddenException("Tik administratorius arba šios įmonės vadybininkas gali tai daryti");
        }
        return company;
    }

    private TimeOff findTimeOffManaged(AuthUser actor, int id) {
        TimeOff off = timeOffRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Laikotarpis nerastas: " + id));
        if (off.getCaretakerId() != null) {
            findManaged(actor, off.getCaretakerId());
        } else {
            findCompanyManaged(actor, off.getCompanyId());
        }
        return off;
    }
}
