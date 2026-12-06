package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.CalendarDtos.BreaksRequest;
import com.example.petregistryapi.dto.CalendarDtos.CalendarResponse;
import com.example.petregistryapi.dto.CalendarDtos.DayResponse;
import com.example.petregistryapi.dto.CalendarDtos.FreeSlot;
import com.example.petregistryapi.dto.CalendarDtos.TimeOffRequest;
import com.example.petregistryapi.dto.CalendarDtos.TimeOffResponse;
import com.example.petregistryapi.dto.CalendarDtos.WorkHoursRequest;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.CalendarService;
import com.example.petregistryapi.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

// The calendar (requirement 8). The free times of a service are public for logged-in users;
// the schedule of a caretaker is for the caretaker, his company's manager and an administrator.
@RestController
@RequestMapping("/api")
public class CalendarController {

    private final CalendarService calendarService;
    private final CatalogService catalogService;

    public CalendarController(CalendarService calendarService, CatalogService catalogService) {
        this.calendarService = calendarService;
        this.catalogService = catalogService;
    }

    // Free start times of a service on a day. caretakerId: only that caretaker's times.
    @GetMapping("/services/{id}/availability")
    public List<FreeSlot> availability(AuthUser actor, @PathVariable int id,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                       @RequestParam(required = false) Integer caretakerId) {
        return catalogService.availability(actor, id, date, caretakerId);
    }

    @GetMapping("/caretakers/{id}/calendar")
    public CalendarResponse calendar(AuthUser actor, @PathVariable int id) {
        return calendarService.get(actor, id);
    }

    @GetMapping("/caretakers/{id}/calendar/day")
    public DayResponse day(AuthUser actor, @PathVariable int id,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return calendarService.day(actor, id, date);
    }

    @PutMapping("/caretakers/{id}/work-hours")
    public CalendarResponse setWorkHours(AuthUser actor, @PathVariable int id,
                                         @Valid @RequestBody WorkHoursRequest body) {
        return calendarService.setWorkHours(actor, id, body.items());
    }

    @PutMapping("/caretakers/{id}/breaks")
    public CalendarResponse setBreaks(AuthUser actor, @PathVariable int id, @Valid @RequestBody BreaksRequest body) {
        return calendarService.setBreaks(actor, id, body.items());
    }

    @PatchMapping("/caretakers/{id}/capacity")
    public CalendarResponse setCapacity(AuthUser actor, @PathVariable int id, @RequestParam int value) {
        return calendarService.setCapacity(actor, id, value);
    }

    @PostMapping("/caretakers/{id}/time-off")
    public ResponseEntity<TimeOffResponse> addTimeOff(AuthUser actor, @PathVariable int id,
                                                      @Valid @RequestBody TimeOffRequest body) {
        TimeOffResponse created = calendarService.addTimeOff(actor, id, body);
        return ResponseEntity.created(URI.create("/api/time-off/" + created.id())).body(created);
    }

    @GetMapping("/companies/{id}/time-off")
    public List<TimeOffResponse> companyTimeOff(AuthUser actor, @PathVariable int id) {
        return calendarService.companyTimeOff(actor, id);
    }

    @PostMapping("/companies/{id}/time-off")
    public ResponseEntity<TimeOffResponse> addCompanyTimeOff(AuthUser actor, @PathVariable int id,
                                                             @Valid @RequestBody TimeOffRequest body) {
        TimeOffResponse created = calendarService.addCompanyTimeOff(actor, id, body);
        return ResponseEntity.created(URI.create("/api/time-off/" + created.id())).body(created);
    }

    @PutMapping("/time-off/{id}")
    public TimeOffResponse updateTimeOff(AuthUser actor, @PathVariable int id, @Valid @RequestBody TimeOffRequest body) {
        return calendarService.updateTimeOff(actor, id, body);
    }

    @DeleteMapping("/time-off/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTimeOff(AuthUser actor, @PathVariable int id) {
        calendarService.deleteTimeOff(actor, id);
    }
}
