package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.ReportDtos.IncidentRequest;
import com.example.petregistryapi.dto.ReportDtos.IncidentResponse;
import com.example.petregistryapi.dto.ReportDtos.PhotoResponse;
import com.example.petregistryapi.dto.ReportDtos.ReportRequest;
import com.example.petregistryapi.dto.ReportDtos.ReportResponse;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.List;

// Doing the service (requirement 11): report, photos, incidents.
@RestController
@RequestMapping("/api")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/reservations/{id}/report")
    public ReportResponse report(AuthUser actor, @PathVariable int id) {
        return reportService.report(actor, id);
    }

    @PutMapping("/reservations/{id}/report")
    public ReportResponse saveReport(AuthUser actor, @PathVariable int id, @Valid @RequestBody ReportRequest body) {
        return reportService.saveReport(actor, id, body);
    }

    @GetMapping("/reservations/{id}/photos")
    public List<PhotoResponse> photos(AuthUser actor, @PathVariable int id) {
        return reportService.photos(actor, id);
    }

    // multipart/form-data with one part named "file"
    @PostMapping(value = "/reservations/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PhotoResponse> addPhoto(AuthUser actor, @PathVariable int id,
                                                  @RequestParam("file") MultipartFile file) {
        PhotoResponse created = reportService.addPhoto(actor, id, file);
        return ResponseEntity.created(URI.create(created.url())).body(created);
    }

    // The picture itself (the app sends the same Authorization header)
    @GetMapping("/photos/{id}")
    public ResponseEntity<byte[]> photo(AuthUser actor, @PathVariable int id) {
        ReportService.PhotoContent content = reportService.photo(actor, id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(content.contentType())).body(content.bytes());
    }

    @DeleteMapping("/photos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(AuthUser actor, @PathVariable int id) {
        reportService.deletePhoto(actor, id);
    }

    @GetMapping("/reservations/{id}/incidents")
    public List<IncidentResponse> incidents(AuthUser actor, @PathVariable int id) {
        return reportService.incidents(actor, id);
    }

    @PostMapping("/reservations/{id}/incidents")
    public ResponseEntity<IncidentResponse> addIncident(AuthUser actor, @PathVariable int id,
                                                        @Valid @RequestBody IncidentRequest body) {
        IncidentResponse created = reportService.addIncident(actor, id, body);
        return ResponseEntity.created(URI.create("/api/incidents/" + created.id())).body(created);
    }

    @DeleteMapping("/incidents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteIncident(AuthUser actor, @PathVariable int id) {
        reportService.deleteIncident(actor, id);
    }
}
